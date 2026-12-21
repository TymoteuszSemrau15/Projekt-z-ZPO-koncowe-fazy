package com.airline.rest;

import com.airline.model.KonspektZajecWidok;
import com.airline.model.MaterialDodatkowyWidok;
import com.airline.service.KonspektZajecService;
import com.airline.service.MaterialDodatkowyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/konspekty")
@RequiredArgsConstructor
public class KonspektRestController {

    private final KonspektZajecService konspektService;
    private final MaterialDodatkowyService materialService;

    @GetMapping("/wydarzenie/{wydarzenieId}")
    public List<KonspektZajecWidok> listaWydarzenia(@PathVariable Long wydarzenieId) {
        return konspektService.listaWydarzenia(wydarzenieId);
    }

    @GetMapping("/blok/{blokId}")
    public List<KonspektZajecWidok> listaBloku(@PathVariable Long blokId) {
        return konspektService.listaBloku(blokId);
    }

    @GetMapping("/oczekujace")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public List<KonspektZajecWidok> oczekujace(@RequestParam(required = false) Long wydarzenieId) {
        return konspektService.oczekujace(wydarzenieId);
    }

    @GetMapping("/{id}")
    public KonspektZajecWidok get(@PathVariable Long id) {
        return konspektService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public KonspektZajecWidok utworz(@RequestBody Map<String, Object> body) {
        return konspektService.utworz(
                toLong(body.get("wydarzenieId")),
                toLong(body.get("blokId")),
                str(body, "tytul"),
                str(body, "celZajec"),
                str(body, "przebieg"),
                str(body, "materialyTekst")
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public KonspektZajecWidok aktualizuj(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return konspektService.aktualizuj(
                id,
                str(body, "tytul"),
                str(body, "celZajec"),
                str(body, "przebieg"),
                str(body, "materialyTekst")
        );
    }

    @PostMapping("/{id}/decyzja")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public KonspektZajecWidok decyduj(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return konspektService.decyduj(id, body.get("status"), body.get("uwagi"));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public void usun(@PathVariable Long id) {
        konspektService.usun(id);
    }

    @GetMapping("/{id}/materialy")
    public List<MaterialDodatkowyWidok> materialyKonspektu(@PathVariable Long id) {
        return materialService.listaKonspektu(id);
    }

    @GetMapping("/blok/{blokId}/materialy")
    public List<MaterialDodatkowyWidok> materialyBloku(@PathVariable Long blokId) {
        return materialService.listaBloku(blokId);
    }

    @PostMapping("/materialy")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public MaterialDodatkowyWidok dodajMaterial(@RequestBody Map<String, Object> body) {
        return materialService.utworz(
                toLong(body.get("blokId")),
                toLong(body.get("konspektId")),
                str(body, "typ"),
                str(body, "tytul"),
                str(body, "mapaLokalizacja"),
                body.get("mapaZoom") == null ? null : Integer.parseInt(body.get("mapaZoom").toString()),
                str(body, "qrZawartosc"),
                str(body, "qrOpis"),
                str(body, "quizJson"),
                str(body, "tresc")
        );
    }

    @DeleteMapping("/materialy/{materialId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public void usunMaterial(@PathVariable Long materialId) {
        materialService.usun(materialId);
    }

    private static String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : v.toString();
    }

    private static Long toLong(Object o) {
        if (o == null || o.toString().isBlank()) return null;
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(o.toString());
    }
}