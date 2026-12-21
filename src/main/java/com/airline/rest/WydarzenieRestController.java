package com.airline.rest;

import com.airline.model.UczestnikWidok;
import com.airline.model.WydarzenieWidok;
import com.airline.service.GoogleKalendarzService;
import com.airline.service.WydarzenieService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.airline.service.GoogleKalendarzService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wydarzenia")
@RequiredArgsConstructor
public class WydarzenieRestController {

    private final WydarzenieService wydarzenieService;
    private final GoogleKalendarzService googleKalendarzService;

    @GetMapping
    public List<WydarzenieWidok> lista() {
        return wydarzenieService.list();
    }

    @GetMapping("/{id}")
    public WydarzenieWidok jeden(@PathVariable Long id) {
        return wydarzenieService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public WydarzenieWidok utworz(@RequestBody Map<String, Object> body) {
        return fromBody(null, body);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public WydarzenieWidok zmien(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return fromBody(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public void usun(@PathVariable Long id) {
        wydarzenieService.delete(id);
    }

    @PostMapping("/{id}/obecnosc")
    public WydarzenieWidok obecnosc(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return wydarzenieService.potwierdz(id, body.get("status"));
    }

    @GetMapping("/{id}/uczestnicy")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public List<UczestnikWidok> uczestnicy(@PathVariable Long id) {
        return wydarzenieService.uczestnicy(id);
    }

    @PostMapping("/google/sync")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public Map<String, Object> syncGoogle() {
        return googleKalendarzService.synchronizuj();
    }


    private WydarzenieWidok fromBody(Long id, Map<String, Object> body) {
        String tytul = str(body, "tytul");
        String opis = str(body, "opis");
        String typ = str(body, "typAkcji");
        String start = str(body, "dataRozpoczecia");
        String end = str(body, "dataZakonczenia");
        String miejsce = str(body, "miejsce");
        String informator = str(body, "informatorTekst");
        boolean zgoda = bool(body, "zgodaWymagana");
        if (id == null) {
            return wydarzenieService.create(tytul, opis, typ, start, end, miejsce, informator, zgoda);
        }
        return wydarzenieService.update(id, tytul, opis, typ, start, end, miejsce, informator, zgoda);
    }

    private static String str(Map<String, Object> body, String key) {
        Object value = body.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static boolean bool(Map<String, Object> body, String key) {
        Object value = body.get(key);
        if (value instanceof Boolean b) return b;
        return value != null && "true".equalsIgnoreCase(String.valueOf(value));
    }
}