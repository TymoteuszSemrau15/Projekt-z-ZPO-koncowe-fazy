package com.airline.rest;

import com.airline.exception.HttpException;
import com.airline.model.Magazyn;
import com.airline.model.PrzedmiotMagazynowy;
import com.airline.service.MagazynService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/magazyn")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
public class MagazynRestController {

    private final MagazynService magazynService;

    @GetMapping("/aktualny")
    public Magazyn aktualny() {
        return magazynService.aktualny();
    }

    @GetMapping("/osoby")
    public List<MagazynService.Osoba> osoby() {
        return magazynService.osoby();
    }

    @GetMapping("/kategorie")
    public List<String> kategorie() {
        return magazynService.kategorie();
    }

    @PostMapping("/kategorie")
    @ResponseStatus(HttpStatus.CREATED)
    public List<String> dodajKategorie(@RequestBody Map<String, Object> body) {
        return magazynService.dodajKategorie(str(body, "nazwa"));
    }

    @GetMapping
    public List<Magazyn> lista() {
        return magazynService.lista();
    }

    @GetMapping("/{id}")
    public Magazyn get(@PathVariable Long id) {
        return magazynService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Magazyn utworz(@RequestBody Map<String, Object> body) {
        String nazwa = str(body, "nazwa");
        if (nazwa == null) nazwa = str(body, "nazwaPomieszczenia");
        return magazynService.utworz(nazwa, toLong(body.get("kwatermistrzId")));
    }

    @PutMapping("/{id}")
    public Magazyn aktualizuj(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return magazynService.aktualizuj(id, str(body, "nazwa"), toLong(body.get("kwatermistrzId")));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void usun(@PathVariable Long id) {
        magazynService.usun(id);
    }

    @PutMapping("/{id}/kwatermistrz")
    public Magazyn ustawKwatermistrza(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return magazynService.ustawKwatermistrza(id, toLong(body.get("kwatermistrzId")));
    }

    @GetMapping("/{id}/klucze")
    public List<MagazynService.Klucz> klucze(@PathVariable Long id) {
        return magazynService.klucze(id);
    }

    @PostMapping("/{id}/klucze")
    @ResponseStatus(HttpStatus.CREATED)
    public void nadajKlucz(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        magazynService.nadajKlucz(id, toLong(body.get("userId")));
    }

    @DeleteMapping("/{id}/klucze/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void odbierzKlucz(@PathVariable Long id, @PathVariable Long userId) {
        magazynService.odbierzKlucz(id, userId);
    }

    @GetMapping("/{id}/przedmioty")
    public List<PrzedmiotMagazynowy> przedmioty(@PathVariable Long id,
                                                @RequestParam(required = false) String kategoria) {
        return magazynService.przedmioty(id, kategoria);
    }

    @GetMapping("/{id}/spis-z-natury")
    public List<PrzedmiotMagazynowy> spisZNatury(@PathVariable Long id) {
        return magazynService.spisZNatury(id);
    }

    @GetMapping("/{id}/spis-z-natury/plik")
    public ResponseEntity<byte[]> spisPlik(@PathVariable Long id) {
        byte[] csv = magazynService.spisCsv(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"spis-z-natury.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv);
    }

    @PostMapping("/{id}/przedmioty")
    @ResponseStatus(HttpStatus.CREATED)
    public PrzedmiotMagazynowy dodajPrzedmiot(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return magazynService.dodajPrzedmiot(
                id,
                str(body, "nazwa"),
                str(body, "kategoria"),
                str(body, "opisMiejsca"),
                pieniadze(body.get("szacowanaWartosc"))
        );
    }

    @PutMapping("/przedmioty/{przedmiotId}")
    public PrzedmiotMagazynowy aktualizujPrzedmiot(@PathVariable Long przedmiotId,
                                                   @RequestBody Map<String, Object> body) {
        return magazynService.aktualizujPrzedmiot(
                przedmiotId,
                str(body, "nazwa"),
                str(body, "kategoria"),
                str(body, "opisMiejsca"),
                pieniadze(body.get("szacowanaWartosc")),
                toLong(body.get("magazynId"))
        );
    }

    @DeleteMapping("/przedmioty/{przedmiotId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void usunPrzedmiot(@PathVariable Long przedmiotId) {
        magazynService.usunPrzedmiot(przedmiotId);
    }

    private static String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : v.toString();
    }

    private static Long toLong(Object o) {
        if (o == null) return null;
        String s = o.toString().trim();
        if (s.isEmpty() || "null".equals(s)) return null;
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(s);
    }

    private static BigDecimal pieniadze(Object o) {
        if (o == null) return null;
        String s = o.toString().trim()
                .replace(" ", "")
                .replace("zł", "")
                .replace("PLN", "")
                .replace("pln", "");
        if (s.isEmpty() || "null".equals(s)) return null;
        s = s.replace(',', '.');
        try {
            return new BigDecimal(s).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Szacowana wartość musi być liczbą.");
        }
    }
}