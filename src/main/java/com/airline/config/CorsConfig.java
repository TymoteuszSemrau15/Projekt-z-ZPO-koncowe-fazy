package com.airline.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Jawna konfiguracja CORS — domyślnie BRAK dozwolonych originów cross-site
 * (puste zhr.cors.allowed-origins = brak dostępu z innych domen do /api/**).
 * Ustaw np. zhr.cors.allowed-origins=https://app.zhr.pl jeśli frontend
 * kiedyś będzie serwowany z innej domeny.
 */
@Configuration
public class CorsConfig {

    @Value("${zhr.cors.allowed-origins:}")
    private String dozwoloneOriginy;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> originy = dozwoloneOriginy.isBlank()
                ? List.of()
                : List.of(dozwoloneOriginy.split(","));

        config.setAllowedOrigins(originy);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "Accept"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}