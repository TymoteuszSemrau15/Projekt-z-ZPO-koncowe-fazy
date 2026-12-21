package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.AppUser;
import com.airline.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final List<String> VALID_ROLES = List.of(
            "ADMIN", "DRUZYNOWY", "KADROWICZ", "ZASTEPOWY", "HARCERZ", "RODZIC", "GOSC"
    );

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Samodzielna rejestracja — zawsze z rolą GOSC, konto wymaga aktywacji przez admina/drużynowego.
     */
    public Long register(String username, String email, String rawPassword) {
        validateUsernameAvailable(username);
        validateEmailAvailable(email);
        validatePasswordStrength(rawPassword);

        AppUser user = AppUser.builder()
                .username(username)
                .email(email.toLowerCase())
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role("GOSC")
                .enabled(false) // czeka na zatwierdzenie przez admina/drużynowego
                .build();
        return userRepository.save(user);
    }

    /**
     * Tworzenie konta przez admina lub drużynowego z wybraną rolą.
     * Konto jest aktywne od razu.
     */
    public Long adminCreateUser(String username, String email, String rawPassword, String role) {
        validateUsernameAvailable(username);
        validateEmailAvailable(email);
        validatePasswordStrength(rawPassword);

        AppUser user = AppUser.builder()
                .username(username)
                .email(email.toLowerCase())
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(normalizeRole(role))
                .enabled(true)
                .build();
        return userRepository.save(user);
    }

    public List<AppUser> listUsers() {
        return userRepository.findAll();
    }

    public List<AppUser> listUsersByRole(String role) {
        return userRepository.findByRole(normalizeRole(role));
    }

    public AppUser getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND,
                        "Nie znaleziono użytkownika o id " + userId));
    }

    /**
     * Zmiana roli użytkownika — tylko ADMIN lub DRUZYNOWY może nadawać role,
     * uprawnienia granularne egzekwowane w warstwie REST.
     */
    public void changeRole(Long userId, String role) {
        AppUser target = getUser(userId);
        String normalized = normalizeRole(role);
        assertCanEdit(target, normalized);
        userRepository.updateRole(userId, normalized);
    }

    public void setEnabled(Long userId, boolean enabled) {
        assertCanEdit(getUser(userId), null);
        userRepository.setEnabled(userId, enabled);
    }

    /**
     * Zmiana hasła — przez samego użytkownika (wymagane stare hasło)
     * lub przez admina (bez starego hasła).
     */
    public void changePassword(Long userId, String newRawPassword) {
        assertCanEdit(getUser(userId), null);
        validatePasswordStrength(newRawPassword);
        userRepository.updatePassword(userId, passwordEncoder.encode(newRawPassword));
    }

    public void deleteUser(Long userId) {
        assertCanEdit(getUser(userId), null);
        userRepository.delete(userId);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void validateUsernameAvailable(String username) {
        if (username == null || username.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa użytkownika nie może być pusta.");
        }
        if (userRepository.existsByUsername(username)) {
            throw new HttpException(HttpStatus.CONFLICT, "Nazwa użytkownika jest już zajęta.");
        }
    }

    private void validateEmailAvailable(String email) {
        if (email == null || email.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Adres e-mail nie może być pusty.");
        }
        if (userRepository.existsByEmail(email.toLowerCase())) {
            throw new HttpException(HttpStatus.CONFLICT, "Ten adres e-mail jest już zarejestrowany.");
        }
    }

    private void validatePasswordStrength(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < 8) {
            throw new HttpException(HttpStatus.BAD_REQUEST,
                    "Hasło musi mieć co najmniej 8 znaków.");
        }
    }

    private void assertCanEdit(AppUser target, String newRole) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean admin = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (admin) {
            return;
        }
        if ("ADMIN".equals(target.getRole()) || "ADMIN".equals(newRole)) {
            throw new HttpException(HttpStatus.FORBIDDEN, "Tylko administrator może zmieniać konto admina.");
        }
    }

    public String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Rola nie może być pusta.");
        }
        // Pozwól na format zarówno "ROLE_ADMIN" jak i "ADMIN"
        String normalized = role.trim().toUpperCase().replaceFirst("^ROLE_", "");
        if (!VALID_ROLES.contains(normalized)) {
            throw new HttpException(HttpStatus.BAD_REQUEST,
                    "Nieprawidłowa rola: " + role + ". Dozwolone: " + VALID_ROLES);
        }
        return normalized;
    }

    public AppUser findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Użytkownik nie istnieje."));
    }
}