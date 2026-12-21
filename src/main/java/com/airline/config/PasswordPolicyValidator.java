package com.airline.config;

import com.airline.exception.HttpException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class PasswordPolicyValidator {

    private static final int MIN_DLUGOSC = 10;

    // minimalna, powszechnie znana lista — rozszerz wg potrzeb (np. plikiem z rockyou-top1000)
    private static final Set<String> ZAKAZANE = Set.of(
            "password", "haslo123", "123456789", "qwerty123", "admin123",
            "zaq12wsx", "iloveyou", "12345678", "harcerz1", "zhrzhrzhr"
    );

    public void sprawdz(String haslo, String username, String email) {
        if (haslo == null || haslo.length() < MIN_DLUGOSC) {
            throw new HttpException(HttpStatus.BAD_REQUEST,
                    "Hasło musi mieć co najmniej " + MIN_DLUGOSC + " znaków.");
        }
        boolean maDuza = haslo.chars().anyMatch(Character::isUpperCase);
        boolean maMala = haslo.chars().anyMatch(Character::isLowerCase);
        boolean maCyfre = haslo.chars().anyMatch(Character::isDigit);
        boolean maSpecjalny = haslo.chars().anyMatch(c -> !Character.isLetterOrDigit(c));

        if (!(maDuza && maMala && maCyfre && maSpecjalny)) {
            throw new HttpException(HttpStatus.BAD_REQUEST,
                    "Hasło musi zawierać wielką i małą literę, cyfrę oraz znak specjalny.");
        }
        String lower = haslo.toLowerCase();
        if (ZAKAZANE.contains(lower)) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "To hasło jest zbyt popularne — wybierz inne.");
        }
        if (username != null && !username.isBlank() && lower.contains(username.toLowerCase())) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Hasło nie może zawierać nazwy użytkownika.");
        }
        if (email != null && !email.isBlank()) {
            String lokalna = email.split("@")[0].toLowerCase();
            if (!lokalna.isBlank() && lower.contains(lokalna)) {
                throw new HttpException(HttpStatus.BAD_REQUEST, "Hasło nie może zawierać części adresu e-mail.");
            }
        }
    }
}