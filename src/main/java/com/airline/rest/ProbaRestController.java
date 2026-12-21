package com.airline.rest;

import com.airline.model.ProbaNaStopien;
import com.airline.model.ZadanieNaProbe;
import com.airline.service.ProbaNaStopienService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/proby")
@RequiredArgsConstructor
public class ProbaRestController {

    private final ProbaNaStopienService probaService;

    @GetMapping("/harcerz/{harcerzId}")
    public List<ProbaNaStopien> listaHarcerza(@PathVariable Long harcerzId) {
        return probaService.listaHarcerza(harcerzId);
    }

    @GetMapping("/{id}")
    public ProbaNaStopienService.ProbaSzczegoly get(@PathVariable Long id) {
        return probaService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public ProbaNaStopien utworz(@RequestBody Map<String, Object> body) {
        return probaService.utworz(
                toLong(body.get("harcerzId")),
                toLong(body.get("opiekunId")),
                str(body, "stopien"),
                toDate(body.get("przewidywanyKoniec"))
        );
    }

    @PostMapping("/{id}/uwagi")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public ProbaNaStopien uwagi(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return probaService.uwagi(id, str(body, "uwagi"), toDate(body.get("przewidywanyKoniec")));
    }

    @PostMapping("/{id}/zakoncz")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public ProbaNaStopien zakoncz(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        boolean ukonczona = body == null || body.get("ukonczona") == null
                || Boolean.parseBoolean(body.get("ukonczona").toString());
        return probaService.zakoncz(id, ukonczona);
    }

    @PostMapping("/{id}/zadania")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public ZadanieNaProbe dodajZadanie(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return probaService.dodajZadanie(
                id,
                str(body, "rodzajZadania"),
                str(body, "trescZadania"),
                str(body, "wyznacznikRealizacji"),
                toDate(body.get("przewidywanyTermin"))
        );
    }

    @PostMapping("/zadania/{zadanieId}/zglos")
    public ZadanieNaProbe zglos(@PathVariable Long zadanieId) {
        return probaService.zglosDoZatwierdzenia(zadanieId);
    }

    @PostMapping("/zadania/{zadanieId}/zatwierdz")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public ZadanieNaProbe zatwierdz(@PathVariable Long zadanieId,
                                    @RequestBody(required = false) Map<String, Object> body) {
        boolean ok = body == null || body.get("zatwierdzone") == null
                || Boolean.parseBoolean(body.get("zatwierdzone").toString());
        return probaService.zatwierdzZadanie(zadanieId, ok);
    }

    @PostMapping("/zadania/{zadanieId}/osoby")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public void przypiszOsoby(@PathVariable Long zadanieId, @RequestBody List<Long> userIds) {
        probaService.przypiszOsoby(zadanieId, userIds);
    }

    @GetMapping("/zadania/{zadanieId}/osoby")
    public List<Long> osoby(@PathVariable Long zadanieId) {
        return probaService.osobyZadania(zadanieId);
    }

    @DeleteMapping("/zadania/{zadanieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public void usunZadanie(@PathVariable Long zadanieId) {
        probaService.usunZadanie(zadanieId);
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

    private static LocalDate toDate(Object o) {
        if (o == null || o.toString().isBlank()) return null;
        return LocalDate.parse(o.toString());
    }
}