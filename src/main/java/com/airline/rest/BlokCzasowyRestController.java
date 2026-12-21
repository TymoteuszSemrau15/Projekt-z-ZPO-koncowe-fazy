package com.airline.rest;

import com.airline.model.BlokCzasowy;
import com.airline.service.BlokCzasowyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wydarzenia/{wydarzenieId}/bloki")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
public class BlokCzasowyRestController {

    private final BlokCzasowyService blokService;

    @GetMapping
    public List<BlokCzasowy> lista(@PathVariable Long wydarzenieId) {
        return blokService.listByWydarzenie(wydarzenieId);
    }

    @GetMapping("/{id}")
    public BlokCzasowy jeden(@PathVariable Long wydarzenieId, @PathVariable Long id) {
        return blokService.get(id, wydarzenieId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BlokCzasowy utworz(@PathVariable Long wydarzenieId, @RequestBody Map<String, Object> body) {
        return blokService.create(wydarzenieId, body);
    }

    @PutMapping("/{id}")
    public BlokCzasowy zmien(@PathVariable Long wydarzenieId, @PathVariable Long id,
                             @RequestBody Map<String, Object> body) {
        return blokService.update(id, wydarzenieId, body);
    }

    @PatchMapping("/uklad")
    public List<BlokCzasowy> uklad(@PathVariable Long wydarzenieId, @RequestBody Map<String, Object> body) {
        return blokService.przestaw(wydarzenieId, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void usun(@PathVariable Long wydarzenieId, @PathVariable Long id) {
        blokService.delete(id, wydarzenieId);
    }
}