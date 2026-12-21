
package com.airline.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Prosty, in-memory limiter żądań per IP + kategoria endpointu
 * (okno stałe, bez dodatkowych zależności). Działa PRZED Spring Security,
 * więc odcina floody zanim dojdą do uwierzytelniania / logiki.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitingFilter.class);

    // limit: maks. żądań w oknie czasowym, per kategoria
    private static final long OKNO_MS = 60_000;
    private static final int LIMIT_LOGIN = 10;     // /login, /api/auth/login, /register, /api/auth/register
    private static final int LIMIT_API = 120;      // /api/**
    private static final int LIMIT_DEFAULT = 300;  // reszta

    private static final class Licznik {
        final AtomicLong oknoStart = new AtomicLong(System.currentTimeMillis());
        final AtomicLong liczba = new AtomicLong(0);
        volatile long ostatniDostep = System.currentTimeMillis();
    }

    private final ConcurrentHashMap<String, Licznik> liczniki = new ConcurrentHashMap<>();
    private final ScheduledExecutorService sprzatacz = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "rate-limit-cleanup");
        t.setDaemon(true);
        return t;
    });

    public RateLimitingFilter() {
        sprzatacz.scheduleAtFixedRate(this::sprzatnijStare, 10, 10, TimeUnit.MINUTES);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String uri = request.getRequestURI();
        String kategoria = kategoria(uri);
        int limit = switch (kategoria) {
            case "login" -> LIMIT_LOGIN;
            case "api" -> LIMIT_API;
            default -> LIMIT_DEFAULT;
        };

        String klucz = kategoria + ":" + ipKlienta(request);
        Licznik l = liczniki.computeIfAbsent(klucz, k -> new Licznik());
        l.ostatniDostep = System.currentTimeMillis();

        long teraz = System.currentTimeMillis();
        long start = l.oknoStart.get();
        if (teraz - start > OKNO_MS) {
            // nowe okno
            l.oknoStart.set(teraz);
            l.liczba.set(0);
        }

        long aktualna = l.liczba.incrementAndGet();
        if (aktualna > limit) {
            log.warn("Rate limit: {} przekroczony limit {} dla {} ({})",
                    ipKlienta(request), limit, uri, kategoria);
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            if (uri.startsWith("/api/")) {
                response.setContentType(MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8");
                response.getWriter().write("{\"error\":\"Zbyt wiele żądań. Spróbuj ponownie za chwilę.\"}");
            } else {
                response.setContentType(MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8");
                response.getWriter().write("Zbyt wiele żądań. Spróbuj ponownie za chwilę.");
            }
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static String kategoria(String uri) {
        if (uri.equals("/login") || uri.equals("/register")
                || uri.equals("/api/auth/login") || uri.equals("/api/auth/register")) {
            return "login";
        }
        if (uri.startsWith("/api/")) {
            return "api";
        }
        return "default";
    }

    private static String ipKlienta(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private void sprzatnijStare() {
        long teraz = System.currentTimeMillis();
        liczniki.entrySet().removeIf(e -> teraz - e.getValue().ostatniDostep > TimeUnit.MINUTES.toMillis(30));
    }
}