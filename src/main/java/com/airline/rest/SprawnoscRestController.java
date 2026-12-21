package com.airline.rest;

import com.airline.model.Sprawnosc;
import com.airline.service.SprawnoscService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sprawnosci")
@RequiredArgsConstructor
public class SprawnoscRestController {

    private final SprawnoscService sprawnoscService;

    @GetMapping
    public List<Sprawnosc> lista(@RequestParam(required = false) String dzial) {
        return sprawnoscService.lista(dzial);
    }

    @GetMapping("/{id}")
    public Sprawnosc get(@PathVariable Long id) {
        return sprawnoscService.get(id);
    }

    @GetMapping("/{id}/powiazane")
    public List<Sprawnosc> powiazane(@PathVariable Long id) {
        return sprawnoscService.powiazane(id);
    }

    @GetMapping("/{id}/kto-ma")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public List<SprawnoscService.Przyznanie> ktoMa(@PathVariable Long id) {
        return sprawnoscService.ktoMa(id);
    }

    @GetMapping("/harcerz/{harcerzId}")
    public List<SprawnoscService.Przyznanie> przyznaneHarcerza(@PathVariable Long harcerzId) {
        return sprawnoscService.przyznaneHarcerza(harcerzId);
    }

    @GetMapping("/statystyki")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public List<SprawnoscService.Statystyka> statystyki() {
        return sprawnoscService.statystyki();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public Sprawnosc utworz(@RequestBody Map<String, Object> body) {
        return sprawnoscService.utworz(
                str(body, "nazwa"),
                toInt(body.get("liczbaGwiazdek"), 0),
                str(body, "dzial"),
                str(body, "wzorDoWyszycia"),
                str(body, "zadaniaDoZrealizowania")
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public Sprawnosc aktualizuj(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return sprawnoscService.aktualizuj(
                id,
                str(body, "nazwa"),
                toInt(body.get("liczbaGwiazdek"), 0),
                str(body, "dzial"),
                str(body, "wzorDoWyszycia"),
                str(body, "zadaniaDoZrealizowania")
        );
    }

    @PostMapping("/{id}/powiaz")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public void powiaz(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        sprawnoscService.powiaz(id, toLong(body.get("sprawnoscId")));
    }

    @PostMapping("/{id}/przyznaj")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public void przyznaj(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        sprawnoscService.przyznaj(toLong(body.get("harcerzId")), id);
    }

    @DeleteMapping("/{id}/przyznanie/{harcerzId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY')")
    public void odbierz(@PathVariable Long id, @PathVariable Long harcerzId) {
        sprawnoscService.odbierz(harcerzId, id);
    }

    @GetMapping("/wyszukaj")
    public List<SprawnoscService.SprawnoscOpcja> wyszukaj(
            @RequestParam(name = "q", defaultValue = "") String q) {
        return sprawnoscService.wyszukaj(q);
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY')")
    public void usun(@PathVariable Long id) {
        sprawnoscService.usun(id);
    }

    private static String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : v.toString();
    }

    private static Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        return Long.parseLong(o.toString());
    }

    private static int toInt(Object o, int def) {
        if (o == null) return def;
        if (o instanceof Number n) return n.intValue();
        return Integer.parseInt(o.toString());
    }
}