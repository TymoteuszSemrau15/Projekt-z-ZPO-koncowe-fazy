package com.airline.rest;

import com.airline.model.Powiadomienie;
import com.airline.service.PowiadomienieService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/powiadomienia")
@RequiredArgsConstructor
public class PowiadomienieRestController {

    private final PowiadomienieService service;

    @GetMapping
    public List<Powiadomienie> moje() {
        return service.moje();
    }

    @GetMapping("/nieprzeczytane")
    public Map<String, Integer> licznik() {
        return Map.of("liczba", service.nieprzeczytane());
    }

    @PostMapping("/{id}/przeczytane")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void przeczytane(@PathVariable Long id) {
        service.przeczytane(id);
    }

    @PostMapping("/przeczytane")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void wszystkie() {
        service.przeczytaneWszystkie();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public Map<String, Integer> wyslij(@RequestBody Map<String, Object> body) {
        Long odbiorca = null;
        Object raw = body.get("odbiorcaId");
        if (raw instanceof Number n) odbiorca = n.longValue();
        else if (raw != null && !raw.toString().isBlank()) odbiorca = Long.parseLong(raw.toString());
        String rola = body.get("rola") == null ? null : body.get("rola").toString();
        String tytul = body.get("tytul") == null ? null : body.get("tytul").toString();
        String tresc = body.get("tresc") == null ? null : body.get("tresc").toString();
        return Map.of("wyslane", service.wyslij(odbiorca, rola, tytul, tresc));
    }

    @PostMapping("/generuj")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public PowiadomienieService.Wynik generuj() {
        return service.generujPrzypomnienia();
    }
}