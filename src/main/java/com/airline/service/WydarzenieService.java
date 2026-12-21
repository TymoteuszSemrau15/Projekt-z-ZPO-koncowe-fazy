package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.AppUser;
import com.airline.model.UczestnikWidok;
import com.airline.model.Wydarzenie;
import com.airline.model.WydarzenieWidok;
import com.airline.repository.AppUserRepository;
import com.airline.repository.WydarzenieRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class WydarzenieService {

    static final Set<String> TYPY = Set.of(
            "ZBIORKA_DRUZYNY", "BIWAK", "ZIMOWISKO", "OBOS", "AKCJA_ZZ", "INNE");
    private static final Set<String> STATUSY = Set.of("POTWIERDZONE", "NIEOBECNY", "NIEPOTWIERDZONE");
    private static final ZoneId WARSZAWA = ZoneId.of("Europe/Warsaw");

    private final WydarzenieRepository wydarzenieRepository;
    private final AppUserRepository userRepository;
    private final GoogleCalendarClient googleCalendar;

    public List<WydarzenieWidok> list() {
        return wydarzenieRepository.findAllForUser(currentUser().getId()).stream().map(WydarzenieWidok::of).toList();
    }

    public WydarzenieWidok get(Long id) {
        return WydarzenieWidok.of(require(id));
    }

    public WydarzenieWidok create(String tytul, String opis, String typ, String start, String end,
                                  String miejsce, String informator, boolean zgoda) {
        requireManager();
        Wydarzenie w = validated(tytul, opis, typ, start, end, miejsce, informator, zgoda);
        w.setUtworzonePrzezId(currentUser().getId());
        String uid = googleCalendar.utworz(w.getTytul(), w.getOpis(), w.getMiejsce(),
                w.getDataRozpoczecia(), w.getDataZakonczenia());
        w.setGoogleUid(uid);
        Long id;
        try {
            id = wydarzenieRepository.insert(w);
        } catch (RuntimeException e) {
            googleCalendar.usun(uid);
            throw e;
        }
        return get(id);
    }

    public WydarzenieWidok update(Long id, String tytul, String opis, String typ, String start, String end,
                                  String miejsce, String informator, boolean zgoda) {
        requireManager();
        require(id);
        Wydarzenie w = validated(tytul, opis, typ, start, end, miejsce, informator, zgoda);
        w.setId(id);
        String uid = wydarzenieRepository.googleUid(id).orElse(null);
        if (uid == null) {
            uid = googleCalendar.utworz(w.getTytul(), w.getOpis(), w.getMiejsce(),
                    w.getDataRozpoczecia(), w.getDataZakonczenia());
            wydarzenieRepository.ustawGoogleUid(id, uid);
        } else {
            googleCalendar.aktualizuj(uid, w.getTytul(), w.getOpis(), w.getMiejsce(),
                    w.getDataRozpoczecia(), w.getDataZakonczenia());
        }
        wydarzenieRepository.update(w);
        return get(id);
    }

    public void delete(Long id) {
        requireManager();
        require(id);
        wydarzenieRepository.googleUid(id).ifPresent(googleCalendar::usun);
        wydarzenieRepository.delete(id);
    }

    public WydarzenieWidok potwierdz(Long id, String status) {
        require(id);
        if (status == null || !STATUSY.contains(status)) {
            throw new HttpException(HttpStatus.BAD_REQUEST,
                    "Status obecności musi być POTWIERDZONE, NIEOBECNY albo NIEPOTWIERDZONE.");
        }
        wydarzenieRepository.upsertObecnosc(id, currentUser().getId(), status);
        return get(id);
    }

    public List<UczestnikWidok> uczestnicy(Long id) {
        requireManager();
        require(id);
        return wydarzenieRepository.uczestnicy(id);
    }

    private Wydarzenie require(Long id) {
        return wydarzenieRepository.findByIdForUser(id, currentUser().getId())
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono wydarzenia."));
    }

    private Wydarzenie validated(String tytul, String opis, String typ, String start, String end,
                                 String miejsce, String informator, boolean zgoda) {
        if (tytul == null || tytul.isBlank() || tytul.length() > 200) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Tytuł jest wymagany i może mieć do 200 znaków.");
        }
        String typNorm = typ == null ? "" : typ.trim().toUpperCase();
        if (!TYPY.contains(typNorm)) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nieprawidłowy typ wydarzenia.");
        }
        OffsetDateTime od = parseDate(start, "Początek");
        OffsetDateTime doKiedy = parseDate(end, "Koniec");
        if (doKiedy.isBefore(od)) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Koniec wydarzenia nie może być wcześniejszy niż początek.");
        }
        return Wydarzenie.builder()
                .tytul(tytul.trim())
                .opis(blankToNull(opis))
                .typAkcji(typNorm)
                .dataRozpoczecia(od)
                .dataZakonczenia(doKiedy)
                .miejsce(blankToNull(miejsce))
                .informatorTekst(blankToNull(informator))
                .zgodaWymagana(zgoda)
                .build();
    }

    private static OffsetDateTime parseDate(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, label + " wydarzenia jest wymagany.");
        }
        String value = raw.trim();
        try {
            if (value.endsWith("Z") || value.contains("+") || value.matches(".*-\\d{2}:\\d{2}$")) {
                return OffsetDateTime.parse(value);
            }
            return LocalDateTime.parse(value).atZone(WARSZAWA).toOffsetDateTime();
        } catch (Exception e) {
            throw new HttpException(HttpStatus.BAD_REQUEST, label + " ma nieprawidłowy format daty.");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private AppUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            throw new HttpException(HttpStatus.UNAUTHORIZED, "Wymagane zalogowanie.");
        }
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new HttpException(HttpStatus.UNAUTHORIZED, "Nie znaleziono konta."));
    }

    private void requireManager() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean ok = auth != null && auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(r -> r.equals("ROLE_ADMIN") || r.equals("ROLE_DRUZYNOWY") || r.equals("ROLE_KADROWICZ"));
        if (!ok) {
            throw new HttpException(HttpStatus.FORBIDDEN, "Wydarzeniami zarządza tylko kadra drużyny.");
        }
    }
}