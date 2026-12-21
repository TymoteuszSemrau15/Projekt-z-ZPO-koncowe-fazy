package com.airline.rest;

import com.airline.model.Rozkaz;
import com.airline.model.RozkazKategoria;
import com.airline.service.RozkazService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rozkazy")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
public class RozkazRestController {

    private final RozkazService rozkazService;

    @GetMapping
    public List<Rozkaz> archiwum() {
        return rozkazService.archiwum();
    }

    @GetMapping("/{id}")
    public RozkazService.RozkazSzczegoly get(@PathVariable Long id) {
        return rozkazService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Rozkaz utworz(@RequestBody Map<String, Object> body) {
        return rozkazService.utworz(
                first(body, "numerRozkazu", "numer"),
                str(body, "jednostka"),
                str(body, "miejsce"),
                str(body, "preambula"),
                first(body, "podpisInstruktora", "podpis"),
                toDate(firstObj(body, "dataUtworzenia", "data"))
        );
    }

    @PutMapping("/{id}")
    public Rozkaz aktualizuj(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return rozkazService.aktualizuj(
                id,
                first(body, "numerRozkazu", "numer"),
                str(body, "jednostka"),
                str(body, "miejsce"),
                str(body, "preambula"),
                first(body, "podpisInstruktora", "podpis"),
                toDate(firstObj(body, "dataUtworzenia", "data"))
        );
    }

    @PostMapping("/{id}/kategorie")
    @ResponseStatus(HttpStatus.CREATED)
    public RozkazKategoria dodajKategorie(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        int kolejnosc = body.get("kolejnosc") != null
                ? Integer.parseInt(body.get("kolejnosc").toString()) : 0;
        return rozkazService.dodajKategorie(id, str(body, "nazwa"), str(body, "tresc"), kolejnosc);
    }

    @DeleteMapping("/kategorie/{kategoriaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void usunKategorie(@PathVariable Long kategoriaId) {
        rozkazService.usunKategorie(kategoriaId);
    }

    @PostMapping("/{id}/sprawnosci")
    public void powiazSprawnosc(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        rozkazService.powiazSprawnosc(id, toLong(body.get("sprawnoscId")));
    }

    @PostMapping("/{id}/proby")
    public void powiazProbe(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        rozkazService.powiazProbe(id, toLong(body.get("probaId")));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        byte[] plik = rozkazService.generatePdf(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"rozkaz-" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(plik);
    }

    @GetMapping(value = "/{id}/podglad", produces = "text/html;charset=UTF-8")
    public String podglad(@PathVariable Long id) {
        return rozkazService.htmlPodgladu(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY')")
    public void usun(@PathVariable Long id) {
        rozkazService.usun(id);
    }

    private static String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : v.toString();
    }

    /** Prefer first key that is present (non-null), for backward-compatible field names. */
    private static String first(Map<String, Object> body, String primary, String fallback) {
        Object v = body.get(primary);
        if (v != null) return v.toString();
        return str(body, fallback);
    }

    private static Object firstObj(Map<String, Object> body, String primary, String fallback) {
        Object v = body.get(primary);
        return v != null ? v : body.get(fallback);
    }

    private static Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(o.toString());
    }

    private static LocalDate toDate(Object o) {
        if (o == null || o.toString().isBlank()) return null;
        return LocalDate.parse(o.toString());
    }
}