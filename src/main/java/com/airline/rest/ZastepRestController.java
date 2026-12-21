package com.airline.rest;

import com.airline.model.HarcerzWidok;
import com.airline.model.Zastep;
import com.airline.service.ZastepService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/zastepy")
@RequiredArgsConstructor
public class ZastepRestController {

    private final ZastepService zastepService;

    @GetMapping
    public List<Zastep> lista() {
        return zastepService.lista();
    }

    @GetMapping("/{id}")
    public Zastep get(@PathVariable Long id) {
        return zastepService.get(id);
    }

    @GetMapping("/{id}/czlonkowie")
    public List<HarcerzWidok> czlonkowie(@PathVariable Long id) {
        return zastepService.czlonkowie(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public Zastep utworz(@RequestBody Map<String, Object> body) {
        return zastepService.utworz(
                str(body, "nazwa"),
                str(body, "listaObrzedow"),
                str(body, "terminZbiorek")
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public Zastep aktualizuj(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return zastepService.aktualizuj(
                id,
                str(body, "nazwa"),
                str(body, "listaObrzedow"),
                str(body, "terminZbiorek"),
                str(body, "listaZrealizowanychZbiorek")
        );
    }

    @PutMapping("/{id}/zdjecie")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public Zastep zdjecie(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return zastepService.ustawZdjecie(id, str(body, "zdjecie"));
    }

    @PutMapping("/{id}/zastepowy")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public Zastep zastepowy(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object v = body.get("harcerzId");
        Long harcerzId = v == null || v.toString().isBlank() ? null : Long.valueOf(v.toString());
        return zastepService.ustawZastepowego(id, harcerzId);
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY')")
    public void usun(@PathVariable Long id) {
        zastepService.usun(id);
    }

    private static String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : v.toString();
    }
}