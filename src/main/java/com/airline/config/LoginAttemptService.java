package com.airline.config;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Prosta, in-memory ochrona przed atakami brute-force na endpoint logowania.
 * Po przekroczeniu limitu nieudanych prób konto (login) jest blokowane na określony czas.
 */
@Component
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final ConcurrentHashMap<String, AtomicInteger> attempts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> lockedUntil = new ConcurrentHashMap<>();

    public void loginFailed(String username) {
        int current = attempts.computeIfAbsent(username, u -> new AtomicInteger(0)).incrementAndGet();
        if (current >= MAX_ATTEMPTS) {
            lockedUntil.put(username, Instant.now().plus(LOCK_DURATION));
        }
    }

    public void loginSucceeded(String username) {
        attempts.remove(username);
        lockedUntil.remove(username);
    }

    public boolean isLocked(String username) {
        Instant until = lockedUntil.get(username);
        if (until == null) return false;
        boolean stillLocked = Instant.now().isBefore(until);
        if (!stillLocked) {
            lockedUntil.remove(username);
            attempts.remove(username);
        }
        return stillLocked;
    }
}
