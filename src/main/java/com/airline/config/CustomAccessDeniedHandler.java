package com.airline.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class CustomAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger logger = LoggerFactory.getLogger(CustomAccessDeniedHandler.class);

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException, ServletException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = (auth != null) ? auth.getName() : "ANONYMOUS";
        String authorities = (auth != null) ? auth.getAuthorities().toString() : "BRAK_ROL";

        logger.warn("403 {} {} user={} roles={}",
                request.getMethod(), request.getRequestURI(), username, authorities);

        String uri = request.getRequestURI() == null ? "" : request.getRequestURI();
        String accept = request.getHeader("Accept");
        boolean api = uri.startsWith("/api/") || (accept != null && accept.contains("application/json")
                && (accept == null || !accept.contains("text/html")));

        if (!api) {
            String msg = URLEncoder.encode("Brak wystarczających uprawnień.", StandardCharsets.UTF_8);
            response.sendRedirect("/wydarzenia?brak=uprawnien&komunikat=" + msg);
            return;
        }

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8");
        response.getWriter().write("{\"error\":\"Brak wystarczających uprawnień do zasobu.\"}");
    }
}