package com.airline.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

/**
 * Podpina LoginAttemptService pod zdarzenia Spring Security,
 * zamiast rozsiewać logikę po kontrolerach.
 */
@Component
@RequiredArgsConstructor
public class AuthenticationEventListenerConfig {

    private final LoginAttemptService loginAttemptService;

    @EventListener
    public void onFailure(AbstractAuthenticationFailureEvent event) {
        loginAttemptService.loginFailed(event.getAuthentication().getName());
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        loginAttemptService.loginSucceeded(event.getAuthentication().getName());
    }
}
