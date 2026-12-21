package com.airline.config;

import com.airline.service.AppUserDetailsService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String[] KADRA = {"ADMIN", "DRUZYNOWY", "KADROWICZ"};
    private static final String[] KADRA_ZASTEP = {"ADMIN", "DRUZYNOWY", "KADROWICZ", "ZASTEPOWY"};
    private static final String[] PROBY = {"ADMIN", "DRUZYNOWY", "KADROWICZ", "ZASTEPOWY", "HARCERZ"};

    private static final RequestMatcher API_MATCHER = new AntPathRequestMatcher("/api/**");

    private final AppUserDetailsService userDetailsService;
    private final CustomAccessDeniedHandler accessDeniedHandler;

    @Value("${server.ssl.enabled:false}")
    private boolean sslEnabled;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        provider.setHideUserNotFoundExceptions(true);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager() {
        return new ProviderManager(authenticationProvider());
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public ServletListenerRegistrationBean<HttpSessionEventPublisher> httpSessionEventPublisher() {
        return new ServletListenerRegistrationBean<>(new HttpSessionEventPublisher());
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.ignoringRequestMatchers(API_MATCHER))

                .headers(headers -> {
                    headers
                            .frameOptions(frame -> frame.sameOrigin())
                            .contentTypeOptions(cto -> {})
                            .referrerPolicy(ref -> ref
                                    .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                            .addHeaderWriter(SecurityHeaderWriters.CONTENT_SECURITY_POLICY)
                            .addHeaderWriter(SecurityHeaderWriters.PERMISSIONS_POLICY)
                            .addHeaderWriter(SecurityHeaderWriters.CROSS_ORIGIN_OPENER_POLICY)
                            .addHeaderWriter(SecurityHeaderWriters.CROSS_ORIGIN_RESOURCE_POLICY)
                            .addHeaderWriter(SecurityHeaderWriters.X_PERMITTED_CROSS_DOMAIN);
                    if (sslEnabled) {
                        headers.httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(false)
                                .maxAgeInSeconds(31_536_000));
                    } else {
                        headers.httpStrictTransportSecurity(hsts -> hsts.disable());
                    }
                })

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .maximumSessions(3)
                        .maxSessionsPreventsLogin(false)
                        .sessionRegistry(sessionRegistry()))

                .authenticationProvider(authenticationProvider())

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/login", "/register", "/css/**", "/js/**",
                                "/favicon.ico", "/error").permitAll()
                        .requestMatchers("/api/auth/login", "/api/auth/register").permitAll()
                        .requestMatchers("/actuator/health").permitAll()

                        .requestMatchers("/admin/**", "/api/admin/**")
                        .hasAnyRole("ADMIN", "DRUZYNOWY")

                        .requestMatchers("/wydarzenie/*/bloki").hasAnyRole(KADRA)
                        .requestMatchers("/api/wydarzenia/*/bloki", "/api/wydarzenia/*/bloki/**")
                        .hasAnyRole(KADRA)
                        .requestMatchers("/api/pliki", "/api/pliki/**").hasAnyRole(KADRA)
                        .requestMatchers(HttpMethod.POST, "/api/wydarzenia/google/sync").hasAnyRole(KADRA)

                        .requestMatchers("/rozkazy", "/rozkazy/**", "/api/rozkazy", "/api/rozkazy/**")
                        .hasAnyRole(KADRA)
                        .requestMatchers("/magazyn", "/magazyn/**", "/api/magazyn", "/api/magazyn/**")
                        .hasAnyRole(KADRA)
                        .requestMatchers("/dokumenty", "/dokumenty/**", "/api/dokumenty", "/api/dokumenty/**")
                        .hasAnyRole(KADRA)
                        .requestMatchers("/kategoryzacja").hasAnyRole(KADRA)

                        .requestMatchers("/harcerze").hasAnyRole(KADRA_ZASTEP)
                        .requestMatchers("/pomysly", "/pomysly/**").hasAnyRole(KADRA_ZASTEP)
                        .requestMatchers("/proby", "/proby/**").hasAnyRole(PROBY)
                        .requestMatchers("/eproba").hasAnyRole(PROBY)

                        .requestMatchers("/profil", "/profil/**", "/harcerze/*").authenticated()

                        .anyRequest().authenticated())

                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/wydarzenia", true)
                        .failureUrl("/login?error")
                        .permitAll())

                .logout(logout -> logout
                        .logoutRequestMatcher(new AntPathRequestMatcher("/logout", "POST"))
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll())

                .exceptionHandling(ex -> ex
                        .accessDeniedHandler(accessDeniedHandler)
                        .authenticationEntryPoint((request, response, authException) -> {
                            String uri = request.getRequestURI() == null ? "" : request.getRequestURI();
                            String accept = request.getHeader("Accept");
                            if (uri.startsWith("/api/") || (accept != null && accept.contains("application/json"))) {
                                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                                response.setContentType(MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8");
                                response.getWriter().write("{\"error\":\"Wymagane uwierzytelnienie.\"}");
                            } else {
                                response.sendRedirect("/login");
                            }
                        }));

        return http.build();
    }
}