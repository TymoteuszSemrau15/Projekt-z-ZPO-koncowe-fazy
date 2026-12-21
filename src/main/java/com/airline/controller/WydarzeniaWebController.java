package com.airline.controller;

import com.airline.exception.HttpException;
import com.airline.model.WydarzenieWidok;
import com.airline.service.WydarzenieService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
@RequiredArgsConstructor
public class WydarzeniaWebController {
    private final WydarzenieService wydarzenieService;

    @GetMapping("/wydarzenia")
    public String wydarzenia() {
        return "wydarzenia";
    }

    @GetMapping("/wydarzenie/{id}/bloki")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public String bloki(@PathVariable Long id, Model model) {
        try {
            WydarzenieWidok w = wydarzenieService.get(id);
            model.addAttribute("wydarzenieId", id);
            model.addAttribute("wydarzenieTytul", w.tytul());
            model.addAttribute("wydarzenieStart", w.dataRozpoczecia() == null ? "" : w.dataRozpoczecia().toString());
            model.addAttribute("wydarzenieKoniec", w.dataZakonczenia() == null ? "" : w.dataZakonczenia().toString());
        } catch (HttpException e) {
            if (HttpStatus.NOT_FOUND.isSameCodeAs(e.getStatusCode())) return "redirect:/wydarzenia";
            throw e;
        }
        return "bloki";
    }
}