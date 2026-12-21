package com.airline.controller;

import com.airline.service.AktualnyUzytkownik;
import com.airline.service.HarcerzService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
@RequiredArgsConstructor
public class ProfilWebController {

    private final HarcerzService harcerzService;
    private final AktualnyUzytkownik aktor;

    @GetMapping("/profil")
    public String profil(Model model) {
        var ja = aktor.wymagaj();
        model.addAttribute("harcerz", harcerzService.szczegoly(ja.getId()));
        model.addAttribute("wlasny", true);
        return "profil";
    }

    @GetMapping("/harcerze/{id}")
    public String karta(@PathVariable Long id, Model model) {
        var ja = aktor.wymagaj();
        model.addAttribute("harcerz", harcerzService.szczegoly(id));
        model.addAttribute("wlasny", ja.getId().equals(id));
        return "profil";
    }
}