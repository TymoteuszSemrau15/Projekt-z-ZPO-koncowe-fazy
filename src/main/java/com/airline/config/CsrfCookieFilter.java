package com.airline.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Wymusza wygenerowanie ciasteczka XSRF-TOKEN przy każdym żądaniu
 * (Spring Security domyślnie generuje token "leniwie" — dopiero gdy
 * ktoś go odczyta). Rejestrowany ręcznie w SecurityConfig, NIE jako @Component,
 * żeby nie dublował się w zwykłym łańcuchu filtrów serwletu.
 */
public class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (token != null) {
            token.getToken(); // efekt uboczny: ustawia ciasteczko XSRF-TOKEN
        }
        filterChain.doFilter(request, response);
    }
}