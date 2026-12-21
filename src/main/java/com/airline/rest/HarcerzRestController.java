package com.airline.rest;

import com.airline.model.HarcerzWidok;
import com.airline.service.AktualnyUzytkownik;
import com.airline.service.CharakterystykaHarcerzaService;
import com.airline.service.HarcerzService;
import com.airline.service.HistoriaPrzynaleznosciService;
import com.airline.service.ZgodaCzlonkowskaService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/harcerze")
@RequiredArgsConstructor
public class HarcerzRestController {

    private final HarcerzService harcerzService;
    private final CharakterystykaHarcerzaService charakterystykaService;
    private final ZgodaCzlonkowskaService zgodaService;
    private final HistoriaPrzynaleznosciService historiaService;
    private final AktualnyUzytkownik aktor;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public List<HarcerzWidok> szukaj(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long zastepId) {
        return harcerzService.szukaj(q, zastepId);
    }

    @GetMapping("/ja")
    public HarcerzWidok ja() {
        return harcerzService.szczegoly(aktor.wymagaj().getId());
    }

    @GetMapping("/zastep/{zastepId}")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public List<HarcerzWidok> czlonkowieZastepu(@PathVariable Long zastepId) {
        return harcerzService.czlonkowieZastepu(zastepId);
    }

    @GetMapping("/{id}")
    public HarcerzWidok szczegoly(@PathVariable Long id) {
        return harcerzService.szczegoly(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public HarcerzWidok aktualizuj(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        harcerzService.aktualizuj(
                id,
                str(body, "imie"),
                str(body, "miano"),
                str(body, "nazwisko"),
                str(body, "stopien"),
                str(body, "funkcjaWDruzynie"),
                str(body, "telefon"),
                str(body, "telefonAwaryjny"),
                toLong(body.get("rodzicId")),
                toLong(body.get("przelozonyId")),
                toLong(body.get("zastepId")),
                boolOrNull(body.get("oplaconeSkladki"))
        );
        zapiszCharakterystykeJesliJest(id, body.get("charakterystyka"));
        return harcerzService.szczegoly(id);
    }

    @PostMapping("/{id}/odejscie")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY')")
    public void odejscie(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        harcerzService.odejscie(id, body != null ? str(body, "opis") : null);
    }

    @PostMapping("/{id}/powrot")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY')")
    public void powrot(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        harcerzService.powrot(id, body != null ? str(body, "opis") : null);
    }

    private void zapiszCharakterystykeJesliJest(Long harcerzId, Object raw) {
        if (!(raw instanceof Map<?, ?> map)) return;
        charakterystykaService.zapisz(
                harcerzId,
                asStr(map.get("tresc")),
                asStr(map.get("mocneStrony")),
                asStr(map.get("slabeStrony")),
                asStr(map.get("zalecenia"))
        );
    }

    private static String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : v.toString();
    }

    private static String asStr(Object v) {
        return v == null ? null : v.toString();
    }

    private static Long toLong(Object o) {
        if (o == null || "".equals(o.toString().trim())) return null;
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(o.toString());
    }

    private static Boolean boolOrNull(Object o) {
        if (o == null) return null;
        if (o instanceof Boolean b) return b;
        return Boolean.parseBoolean(o.toString());
    }
}