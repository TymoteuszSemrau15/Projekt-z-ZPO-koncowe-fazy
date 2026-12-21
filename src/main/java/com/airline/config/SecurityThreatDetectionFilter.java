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
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Lekki filtr sygnaturowy (WAF-lite). Blokuje oczywiste próby SQLi/XSS/
 * path traversal / JNDI lookup w parametrach żądania i query stringu.
 * Nie zastępuje parametryzowanych zapytań ani escapowania w Thymeleaf —
 * to dodatkowa warstwa i log audytowy.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 7)
public class SecurityThreatDetectionFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger("SECURITY-AUDIT");

    private static final List<Pattern> WZORCE = List.of(
            Pattern.compile("(?i)(\\bunion\\b\\s+\\bselect\\b)"),
            Pattern.compile("(?i)(\\bor\\b|\\band\\b)\\s+['\"]?\\d+['\"]?\\s*=\\s*['\"]?\\d+"),
            Pattern.compile("(?i)'\\s*or\\s*'?1'?\\s*=\\s*'?1"),
            Pattern.compile("(?i)(--|#)\\s*$"),
            Pattern.compile("(?i)<\\s*script\\b"),
            Pattern.compile("(?i)javascript:"),
            Pattern.compile("(?i)on\\w+\\s*="),             // onerror=, onload=...
            Pattern.compile("\\.\\./\\.\\./"),
            Pattern.compile("(?i)\\$\\{jndi:"),
            Pattern.compile("\\u0000")
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String podejrzany = sprawdzParametry(request);
        if (podejrzany == null) {
            podejrzany = sprawdzSciezke(request.getRequestURI());
        }

        if (podejrzany != null) {
            log.warn("Zablokowano podejrzane żądanie: ip={} metoda={} uri={} wzorzec={}",
                    request.getRemoteAddr(), request.getMethod(), request.getRequestURI(), podejrzany);
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8");
            response.getWriter().write("{\"error\":\"Żądanie odrzucone przez filtr bezpieczeństwa.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String sprawdzParametry(HttpServletRequest request) {
        Enumeration<String> nazwy = request.getParameterNames();
        while (nazwy.hasMoreElements()) {
            String nazwa = nazwy.nextElement();
            for (String wartosc : request.getParameterValues(nazwa)) {
                String trafienie = dopasuj(wartosc);
                if (trafienie != null) {
                    return nazwa + "=" + trafienie;
                }
            }
        }
        return null;
    }

    private String sprawdzSciezke(String uri) {
        return dopasuj(uri);
    }

    private String dopasuj(String wartosc) {
        if (wartosc == null) return null;
        for (Pattern p : WZORCE) {
            if (p.matcher(wartosc).find()) {
                return p.pattern();
            }
        }
        return null;
    }
}