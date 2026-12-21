
package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.AppUser;
import com.airline.model.BlokCzasowy;
import com.airline.repository.AppUserRepository;
import com.airline.repository.BlokCzasowyRepository;
import com.airline.repository.WydarzenieRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BlokCzasowyService {

    private static final Set<String> PRIORYTETY = Set.of(
            "NISKI", "NORMALNY", "WYSOKI", "KRYTYCZNY"
    );

    private static final Set<String> STATUSY = Set.of(
            "DO_ZROBIENIA",
            "W_TRAKCIE",
            "PRAWIE",
            "SKONCZONE",
            "DO_SPRAWDZENIA"
    );

    private static final ZoneId WARSZAWA =
            ZoneId.of("Europe/Warsaw");

    private static final int MAX_CZESCI = 24;

    private final BlokCzasowyRepository blokRepository;
    private final WydarzenieRepository wydarzenieRepository;
    private final AppUserRepository userRepository;
    private final PlikiStorage plikiStorage;
    private final ObjectMapper objectMapper;

    // =====================================================
    // LISTA BLOKÓW
    // =====================================================

    public List<BlokCzasowy> listByWydarzenie(Long wydarzenieId) {
        requireKadra();
        requireWydarzenie(wydarzenieId);

        return blokRepository.findByWydarzenieId(wydarzenieId);
    }

    public BlokCzasowy get(Long blokId, Long wydarzenieId) {
        requireKadra();

        return requireBlok(blokId, wydarzenieId);
    }

    // =====================================================
    // TWORZENIE BLOKU
    // =====================================================

    public BlokCzasowy create(
            Long wydarzenieId,
            Map<String, Object> body
    ) {
        requireKadra();
        requireWydarzenie(wydarzenieId);

        BlokCzasowy b = fromBody(body);

        b.setWydarzenieId(wydarzenieId);

        b.setKolejnosc(
                blokRepository.nextKolejnosc(
                        wydarzenieId,
                        b.getStatus()
                )
        );

        Long id = blokRepository.insert(b);

        return blokRepository.findById(id).orElseThrow();
    }

    // =====================================================
    // EDYCJA BLOKU
    // =====================================================

    public BlokCzasowy update(
            Long blokId,
            Long wydarzenieId,
            Map<String, Object> body
    ) {
        requireKadra();

        BlokCzasowy current = requireBlok(
                blokId,
                wydarzenieId
        );

        BlokCzasowy b = fromBody(body);

        b.setId(blokId);
        b.setWydarzenieId(wydarzenieId);

        if (Objects.equals(
                b.getStatus(),
                current.getStatus()
        )) {
            b.setKolejnosc(
                    current.getKolejnosc() == null
                            ? 0
                            : current.getKolejnosc()
            );
        } else {
            b.setKolejnosc(
                    blokRepository.nextKolejnosc(
                            wydarzenieId,
                            b.getStatus()
                    )
            );
        }

        blokRepository.update(b);

        return blokRepository.findById(blokId).orElseThrow();
    }

    // =====================================================
    // ZMIANA KOLEJNOŚCI I STATUSU
    // =====================================================

    @Transactional
    public List<BlokCzasowy> przestaw(
            Long wydarzenieId,
            Map<String, Object> body
    ) {
        requireKadra();
        requireWydarzenie(wydarzenieId);

        String status = str(body, "status");

        if (status == null || status.isBlank()) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Brak statusu."
            );
        }

        status = status.trim().toUpperCase();

        if (!STATUSY.contains(status)) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Nieprawidłowy status."
            );
        }

        Object raw = body.get("ids");

        if (!(raw instanceof List<?> lista) || lista.isEmpty()) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Brak listy bloków."
            );
        }

        List<Long> ids = new ArrayList<>();

        for (Object item : lista) {
            Long id = asLong(item);

            if (id == null || ids.contains(id)) {
                continue;
            }

            if (!blokRepository.existsByWydarzenie(
                    id,
                    wydarzenieId
            )) {
                throw new HttpException(
                        HttpStatus.NOT_FOUND,
                        "Nie znaleziono bloku dla tego wydarzenia."
                );
            }

            ids.add(id);
        }

        if (ids.isEmpty()) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Brak listy bloków."
            );
        }

        for (int i = 0; i < ids.size(); i++) {
            blokRepository.updateStatus(
                    ids.get(i),
                    status,
                    i
            );
        }

        return listByWydarzenie(wydarzenieId);
    }

    // =====================================================
    // USUWANIE
    // =====================================================

    public void delete(
            Long blokId,
            Long wydarzenieId
    ) {
        requireKadra();

        requireBlok(blokId, wydarzenieId);

        blokRepository.delete(blokId);
    }

    // =====================================================
    // WALIDACJA DANYCH BLOKU
    // =====================================================

    private BlokCzasowy fromBody(
            Map<String, Object> body
    ) {
        String nazwa = str(body, "nazwaBlobku");

        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Nazwa bloku jest wymagana."
            );
        }

        nazwa = nazwa.trim();

        if (nazwa.length() > 200) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Nazwa bloku może mieć najwyżej 200 znaków."
            );
        }

        String priorytet = str(body, "priorytet");

        if (priorytet == null || priorytet.isBlank()) {
            priorytet = "NORMALNY";
        }

        priorytet = priorytet.trim().toUpperCase();

        if (!PRIORYTETY.contains(priorytet)) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Nieprawidłowy priorytet."
            );
        }

        String status = str(body, "status");

        if (status == null || status.isBlank()) {
            status = "DO_ZROBIENIA";
        }

        status = status.trim().toUpperCase();

        if (!STATUSY.contains(status)) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Nieprawidłowy status."
            );
        }

        Long odpowiedzialnyId = longVal(
                body,
                "odpowiedzialnyId"
        );

        if (odpowiedzialnyId != null) {
            userRepository.findById(odpowiedzialnyId)
                    .orElseThrow(() -> new HttpException(
                            HttpStatus.BAD_REQUEST,
                            "Nie znaleziono użytkownika odpowiedzialnego."
                    ));
        }

        OffsetDateTime start = parseDate(
                str(body, "czasStart")
        );

        OffsetDateTime koniec = parseDate(
                str(body, "czasKoniec")
        );

        // Każda godzina musi być pełną godziną
        // lub połówką godziny.

        validateHalfHour(start, "Początek");
        validateHalfHour(koniec, "Koniec");

        // Koniec musi być późniejszy niż początek.

        if (start != null && koniec != null) {
            if (!koniec.isAfter(start)) {
                throw new HttpException(
                        HttpStatus.BAD_REQUEST,
                        "Koniec bloku musi być późniejszy niż początek."
                );
            }
        }

        OffsetDateTime termin = parseDate(
                str(body, "terminOddania")
        );

        return BlokCzasowy.builder()
                .nazwaBlobku(nazwa)
                .opis(opisZBody(body))
                .szczegoly(blank(str(body, "szczegoly")))
                .priorytet(priorytet)
                .status(status)
                .odpowiedzialnyId(odpowiedzialnyId)
                .terminOddania(termin)
                .czasStart(start)
                .czasKoniec(koniec)
                .build();
    }

    private void validateHalfHour(
            OffsetDateTime date,
            String fieldName
    ) {
        if (date == null) {
            return;
        }

        int minute = date.getMinute();

        boolean validMinute =
                minute == 0 || minute == 30;

        boolean validSeconds =
                date.getSecond() == 0
                        && date.getNano() == 0;

        if (!validMinute || !validSeconds) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    fieldName
                            + " musi przypadać na pełną godzinę "
                            + "lub pół godziny (np. 11:00, 11:30)."
            );
        }
    }

    // =====================================================
    // OBSŁUGA OPISU I JEGO ELEMENTÓW
    // =====================================================

    private String opisZBody(
            Map<String, Object> body
    ) {
        if (body.containsKey("czesci")) {
            return encodeCzesci(body.get("czesci"));
        }

        String opis = blank(str(body, "opis"));

        if (opis == null) {
            return null;
        }

        String trimmed = opis.trim();

        if (trimmed.startsWith("{")) {
            try {
                JsonNode node = objectMapper.readTree(trimmed);

                if (node.has("czesci")
                        && node.get("czesci").isArray()) {

                    return encodeCzesci(
                            objectMapper.convertValue(
                                    node.get("czesci"),
                                    List.class
                            )
                    );
                }
            } catch (Exception ignored) {
                // Zwykły tekst, nie JSON.
            }
        }

        if (opis.length() > 8000) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Opis jest za długi."
            );
        }

        return opis;
    }

    private String encodeCzesci(Object raw) {
        if (raw == null) {
            return null;
        }

        if (!(raw instanceof List<?> list)) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Opis ma złą postać."
            );
        }

        if (list.size() > MAX_CZESCI) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Za dużo elementów opisu."
            );
        }

        List<Map<String, String>> out = new ArrayList<>();

        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new HttpException(
                        HttpStatus.BAD_REQUEST,
                        "Opis ma złą postać."
                );
            }

            String rodzaj = mapStr(map, "rodzaj");

            if ("tekst".equals(rodzaj)) {
                String tresc = mapStr(map, "tresc");

                if (tresc == null || tresc.isBlank()) {
                    continue;
                }

                if (tresc.length() > 4000) {
                    throw new HttpException(
                            HttpStatus.BAD_REQUEST,
                            "Akapit jest za długi."
                    );
                }

                out.add(Map.of(
                        "rodzaj", "tekst",
                        "tresc", tresc.trim()
                ));

            } else if ("obraz".equals(rodzaj)) {
                String plik = mapStr(map, "plik");

                if (!plikiStorage.dopuszczalnaNazwa(plik)
                        || !plikiStorage.istnieje(plik)) {
                    throw new HttpException(
                            HttpStatus.BAD_REQUEST,
                            "Brakuje zdjęcia w opisie."
                    );
                }

                Map<String, String> row = new LinkedHashMap<>();

                row.put("rodzaj", "obraz");
                row.put("plik", plik);

                String podpis = mapStr(map, "podpis");

                if (podpis != null && !podpis.isBlank()) {
                    if (podpis.length() > 160) {
                        throw new HttpException(
                                HttpStatus.BAD_REQUEST,
                                "Podpis zdjęcia jest za długi."
                        );
                    }

                    row.put("podpis", podpis.trim());
                }

                out.add(row);

            } else if (rodzaj == null || rodzaj.isBlank()) {
                continue;

            } else {
                throw new HttpException(
                        HttpStatus.BAD_REQUEST,
                        "Nieznany element opisu."
                );
            }
        }

        if (out.isEmpty()) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(
                    Map.of(
                            "format", "czesci",
                            "czesci", out
                    )
            );
        } catch (JsonProcessingException e) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Nie udało się zapisać opisu."
            );
        }
    }

    // =====================================================
    // SPRAWDZANIE WYDARZENIA I BLOKU
    // =====================================================

    private void requireWydarzenie(Long id) {
        wydarzenieRepository.findByIdForUser(
                        id,
                        currentUser().getId()
                )
                .orElseThrow(() -> new HttpException(
                        HttpStatus.NOT_FOUND,
                        "Nie znaleziono wydarzenia."
                ));
    }

    private BlokCzasowy requireBlok(
            Long blokId,
            Long wydarzenieId
    ) {
        requireWydarzenie(wydarzenieId);

        if (!blokRepository.existsByWydarzenie(
                blokId,
                wydarzenieId
        )) {
            throw new HttpException(
                    HttpStatus.NOT_FOUND,
                    "Nie znaleziono bloku dla tego wydarzenia."
            );
        }

        return blokRepository.findById(blokId)
                .orElseThrow(() -> new HttpException(
                        HttpStatus.NOT_FOUND,
                        "Nie znaleziono bloku."
                ));
    }

    // =====================================================
    // UŻYTKOWNIK I UPRAWNIENIA
    // =====================================================

    private AppUser currentUser() {
        Authentication auth =
                SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || auth.getName() == null) {
            throw new HttpException(
                    HttpStatus.UNAUTHORIZED,
                    "Wymagane zalogowanie."
            );
        }

        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new HttpException(
                        HttpStatus.UNAUTHORIZED,
                        "Nie znaleziono konta."
                ));
    }

    private void requireKadra() {
        Authentication auth =
                SecurityContextHolder.getContext().getAuthentication();

        boolean ok = auth != null
                && auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(r ->
                        r.equals("ROLE_ADMIN")
                                || r.equals("ROLE_DRUZYNOWY")
                                || r.equals("ROLE_KADROWICZ")
                );

        if (!ok) {
            throw new HttpException(
                    HttpStatus.FORBIDDEN,
                    "Bloki są dostępne tylko dla kadry, drużynowego i administratora."
            );
        }
    }

    // =====================================================
    // POMOCNICZE
    // =====================================================

    private static String str(
            Map<String, Object> body,
            String key
    ) {
        Object v = body.get(key);

        return v == null ? null : String.valueOf(v);
    }

    private static String mapStr(
            Map<?, ?> map,
            String key
    ) {
        Object v = map.get(key);

        return v == null ? null : String.valueOf(v);
    }

    private static Long longVal(
            Map<String, Object> body,
            String key
    ) {
        return asLong(body.get(key));
    }

    private static Long asLong(Object v) {
        if (v == null) {
            return null;
        }

        String s = String.valueOf(v);

        if (s.isBlank() || "null".equals(s)) {
            return null;
        }

        if (v instanceof Number n) {
            return n.longValue();
        }

        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String blank(String v) {
        return (v == null || v.isBlank())
                ? null
                : v.trim();
    }

    private OffsetDateTime parseDate(String raw) {
        if (raw == null
                || raw.isBlank()
                || "null".equals(raw)) {
            return null;
        }

        try {
            if (raw.endsWith("Z")
                    || raw.contains("+")
                    || raw.matches(".*-\\d{2}:\\d{2}$")) {

                return OffsetDateTime.parse(raw);
            }

            return LocalDateTime.parse(raw)
                    .atZone(WARSZAWA)
                    .toOffsetDateTime();

        } catch (Exception e) {
            throw new HttpException(
                    HttpStatus.BAD_REQUEST,
                    "Nieprawidłowy format daty: " + raw
            );
        }
    }
}
