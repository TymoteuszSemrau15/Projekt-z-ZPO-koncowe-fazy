package com.airline.config;

import com.airline.model.AppUser;
import com.airline.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Inicjalizacja konta startowego ADMIN.
 * Hasło NIGDY nie jest zahardkodowane:
 *  - jeśli ustawiono zmienną środowiskową ADMIN_PASSWORD, używamy jej,
 *  - w przeciwnym razie generujemy losowe, silne hasło i wypisujemy je
 *    JEDEN RAZ w logach przy starcie (trzeba je zapisać i od razu zmienić).
 */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);
    private static final String ZNAKI =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%&*";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${ADMIN_USERNAME:admin}")
    private String adminUsername;

    @Value("${ADMIN_PASSWORD:}")
    private String adminPasswordFromEnv;

    @Override
    public void run(String... args) {
        if (!userRepository.existsByUsername(adminUsername)) {
            String haslo = (adminPasswordFromEnv != null && !adminPasswordFromEnv.isBlank())
                    ? adminPasswordFromEnv
                    : losoweHaslo(20);

            userRepository.save(AppUser.builder()
                    .username(adminUsername)
                    .email("admin@zhr.local")
                    .passwordHash(passwordEncoder.encode(haslo))
                    .role("ADMIN")
                    .enabled(true)
                    .build());

            if (adminPasswordFromEnv == null || adminPasswordFromEnv.isBlank()) {
                logger.warn("=================================================================");
                logger.warn("Utworzono konto startowe ADMIN: {} / {}", adminUsername, haslo);
                logger.warn("ZAPISZ TO HASŁO I ZMIEŃ JE NATYCHMIAST PO PIERWSZYM LOGOWANIU.");
                logger.warn("Aby uniknąć losowego hasła, ustaw zmienną środowiskową ADMIN_PASSWORD.");
                logger.warn("=================================================================");
            } else {
                logger.info("Utworzono konto startowe ADMIN: {} (hasło z ADMIN_PASSWORD).", adminUsername);
            }
        }
        // Konto "druzynowy" z zahardkodowanym hasłem zostało celowo usunięte —
        // konta z rolami inne niż pierwszy admin twórz przez panel /admin/uzytkownicy
        // albo przez UserService.adminCreateUser(...).
    }

    private static String losoweHaslo(int dlugosc) {
        StringBuilder sb = new StringBuilder(dlugosc);
        for (int i = 0; i < dlugosc; i++) {
            sb.append(ZNAKI.charAt(RANDOM.nextInt(ZNAKI.length())));
        }
        return sb.toString();
    }
}