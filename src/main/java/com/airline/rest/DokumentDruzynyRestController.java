package com.airline.rest;

import com.airline.model.DokumentDruzynyRequest;
import com.airline.model.DokumentDruzynyWidok;
import com.airline.service.DokumentDruzynyService;
import com.airline.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dokumenty")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
public class DokumentDruzynyRestController {

    private final DokumentDruzynyService service;
    private final UserService userService;

    @GetMapping
    public List<DokumentDruzynyWidok> lista(
            @RequestParam(required = false) String typ,
            @RequestParam(required = false) String q) {
        return service.lista(typ, q);
    }

    @GetMapping("/{id}")
    public DokumentDruzynyWidok get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping
    public DokumentDruzynyWidok create(
            @Valid @RequestBody DokumentDruzynyRequest req,
            @AuthenticationPrincipal UserDetails principal) {
        long userId = userService.findByUsername(principal.getUsername()).getId();
        return service.create(req, userId);
    }

    @PutMapping("/{id}")
    public DokumentDruzynyWidok update(
            @PathVariable long id,
            @Valid @RequestBody DokumentDruzynyRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable long id) {
        byte[] pdf = service.generatePdf(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"dokument-" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/plan-pracy/z-charakterystyki")
    public DokumentDruzynyWidok wczytajCharakterystyke(
            @RequestBody(required = false) Map<String, Long> body,
            @AuthenticationPrincipal UserDetails principal) {
        long userId = userService.findByUsername(principal.getUsername()).getId();
        Long charId = body != null ? body.get("charakterystykaId") : null;
        return service.wczytajCharakterystykeDoPlanu(charId, userId);
    }

    @GetMapping("/kategoryzacja-url")
    public Map<String, String> kategoryzacjaUrl() {
        return Map.of("url", "https://ekategoryzacja-nowa.zhr.pl/kategoryzacja");
    }
}