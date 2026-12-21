package com.airline.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.stream.Collectors;

/**
 * Loguje każde żądanie HTTP: metoda, URI, status, czas, użytkownik, body (API).
 * Włączone zawsze — na produkcję później zawęź do profilu dev.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger("HTTP");

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        // pomijamy statyczne pliki, żeby nie zaśmiecać logów
        String uri = request.getRequestURI();
        if (uri.startsWith("/css/") || uri.startsWith("/js/") || uri.startsWith("/favicon")
                || uri.startsWith("/actuator/")) {
            filterChain.doFilter(request, response);
            return;
        }

        long start = System.currentTimeMillis();
        ContentCachingRequestWrapper req = new ContentCachingRequestWrapper(request);
        ContentCachingResponseWrapper res = new ContentCachingResponseWrapper(response);

        try {
            filterChain.doFilter(req, res);
        } finally {
            long ms = System.currentTimeMillis() - start;
            String user = req.getUserPrincipal() != null ? req.getUserPrincipal().getName() : "-";
            String query = req.getQueryString() != null ? "?" + req.getQueryString() : "";
            String body = "";
            byte[] buf = req.getContentAsByteArray();
            if (buf.length > 0 && buf.length < 4000 && uri.startsWith("/api/")) {
                body = new String(buf, StandardCharsets.UTF_8).replaceAll("\\s+", " ");
            }

            log.info("{} {}{} -> {} ({} ms) user={} body={}",
                    req.getMethod(),
                    uri,
                    query,
                    res.getStatus(),
                    ms,
                    user,
                    body.isEmpty() ? "-" : body);

            if (res.getStatus() >= 400) {
                String headers = Collections.list(req.getHeaderNames()).stream()
                        .map(h -> h + "=" + req.getHeader(h))
                        .collect(Collectors.joining("; "));
                log.warn("Błąd {} {} | headers: {}", res.getStatus(), uri, headers);
            }

            res.copyBodyToResponse();
        }
    }
}