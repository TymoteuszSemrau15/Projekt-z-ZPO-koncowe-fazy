package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.AppUser;
import com.airline.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Wspólne „kto jest zalogowany" dla nowych serwisów.
 * Role w tokenie są z prefiksem ROLE_, w bazie bez prefiksu.
 */
@Component
@RequiredArgsConstructor
public class AktualnyUzytkownik {

    private final AppUserRepository users;

    public AppUser wymagaj() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null || "anonymousUser".equals(auth.getName())) {
            throw new HttpException(HttpStatus.UNAUTHORIZED, "Wymagane zalogowanie.");
        }
        return users.findByUsername(auth.getName())
                .orElseThrow(() -> new HttpException(HttpStatus.UNAUTHORIZED, "Nie znaleziono konta."));
    }

    public boolean maRole(String... roleBezPrefixu) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        return auth.getAuthorities().stream().anyMatch(a -> {
            String r = a.getAuthority();
            for (String oczekiwana : roleBezPrefixu) {
                if (r.equals("ROLE_" + oczekiwana) || r.equals(oczekiwana)) {
                    return true;
                }
            }
            return false;
        });
    }

    public boolean kadraZalogowana() {
        return maRole("ADMIN", "DRUZYNOWY", "KADROWICZ");
    }

    public void kadra() {
        if (!kadraZalogowana()) {
            throw new HttpException(HttpStatus.FORBIDDEN,
                    "Ta operacja jest dostępna tylko dla kadry, drużynowego i administratora.");
        }
    }

    public void kadraLubZastepowy() {
        if (!maRole("ADMIN", "DRUZYNOWY", "KADROWICZ", "ZASTEPOWY")) {
            throw new HttpException(HttpStatus.FORBIDDEN,
                    "Ta operacja jest dostępna dla zastępowego i kadry.");
        }
    }
}