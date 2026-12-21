package com.airline.config;

import org.springframework.security.web.header.HeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

/**
 * Dodatkowe nagłówki bezpieczeństwa, których nie da się ustawić
 * przez wbudowane metody HttpSecurity.headers(...).
 * Rejestrowane w SecurityConfig przez addHeaderWriter(...).
 */
public final class SecurityHeaderWriters {

    private SecurityHeaderWriters() {}

    public static final HeaderWriter CONTENT_SECURITY_POLICY = new StaticHeadersWriter(
            "Content-Security-Policy",
            "default-src 'self'; "
                    + "script-src 'self'; "
                    + "style-src 'self' 'unsafe-inline'; "
                    + "img-src 'self' data:; "
                    + "font-src 'self'; "
                    + "connect-src 'self'; "
                    + "frame-src 'self' https://calendar.google.com; "
                    + "frame-ancestors 'self'; "
                    + "base-uri 'self'; "
                    + "form-action 'self'; "
                    + "object-src 'none'"
    );

    public static final HeaderWriter PERMISSIONS_POLICY = new StaticHeadersWriter(
            "Permissions-Policy",
            "geolocation=(), microphone=(), camera=(), payment=(), usb=(), fullscreen=(self)"
    );

    public static final HeaderWriter CROSS_ORIGIN_OPENER_POLICY = new StaticHeadersWriter(
            "Cross-Origin-Opener-Policy", "same-origin");

    public static final HeaderWriter CROSS_ORIGIN_RESOURCE_POLICY = new StaticHeadersWriter(
            "Cross-Origin-Resource-Policy", "same-origin");

    public static final HeaderWriter X_PERMITTED_CROSS_DOMAIN = new StaticHeadersWriter(
            "X-Permitted-Cross-Domain-Policies", "none");
}