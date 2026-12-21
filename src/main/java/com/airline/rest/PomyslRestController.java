package com.airline.rest;

import com.airline.model.PomyslZKoszyka;
import com.airline.model.Sprawnosc;
import com.airline.service.PomyslZKoszykaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pomysly")
@RequiredArgsConstructor
public class PomyslRestController {

    private final PomyslZKoszykaService pomyslService;

    @GetMapping
    public List<PomyslZKoszyka> lista(@RequestParam(required = false) String dziedzina,
                                      @RequestParam(required = false) String q) {
        return pomyslService.lista(dziedzina, q);
    }

    @GetMapping("/{id}")
    public PomyslZKoszyka get(@PathVariable Long id) {
        return pomyslService.get(id);
    }

    @GetMapping("/{id}/sprawnosci")
    public List<Sprawnosc> sprawnosci(@PathVariable Long id) {
        return pomyslService.sprawnosci(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public PomyslZKoszyka utworz(@RequestBody Map<String, Object> body) {
        return pomyslService.utworz(
                str(body, "temat"),
                str(body, "tresc"),
                str(body, "dziedzina"),
                str(body, "dzial"),
                toInt(body.get("priorytet"), 0),
                toIntObj(body.get("przewidywanyCzas")),
                str(body, "zalecanyOkres")
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public PomyslZKoszyka aktualizuj(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return pomyslService.aktualizuj(
                id,
                str(body, "temat"),
                str(body, "tresc"),
                str(body, "dziedzina"),
                str(body, "dzial"),
                toInt(body.get("priorytet"), 0),
                toIntObj(body.get("przewidywanyCzas")),
                str(body, "zalecanyOkres")
        );
    }

    @PutMapping("/{id}/sprawnosci")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public void ustawSprawnosci(@PathVariable Long id, @RequestBody List<Long> sprawnoscIds) {
        pomyslService.ustawSprawnosci(id, sprawnoscIds);
    }

    @GetMapping("/{id}/zastepy")
    public List<Map<String, Object>> zastepy(@PathVariable Long id) {
        return pomyslService.realizacjeZastepow(id);
    }

    @PutMapping("/{id}/zastepy/{zastepId}")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public void ustawZastep(@PathVariable Long id,
                            @PathVariable Long zastepId,
                            @RequestBody Map<String, Object> body) {
        Object v = body.get("zrealizowany");
        boolean zrealizowany = Boolean.TRUE.equals(v) || "true".equals(String.valueOf(v));
        pomyslService.ustawRealizacje(id, zastepId, zrealizowany);
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public void usun(@PathVariable Long id) {
        pomyslService.usun(id);
    }

    private static String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : v.toString();
    }

    private static int toInt(Object o, int def) {
        if (o == null) return def;
        if (o instanceof Number n) return n.intValue();
        return Integer.parseInt(o.toString());
    }

    private static Integer toIntObj(Object o) {
        if (o == null || o.toString().isBlank()) return null;
        if (o instanceof Number n) return n.intValue();
        return Integer.parseInt(o.toString());
    }
}