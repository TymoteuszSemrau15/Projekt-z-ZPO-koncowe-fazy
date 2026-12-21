package com.airline.controller;

import com.airline.config.ZhrLinkiProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class PrzekierowaniaWebController {

    private final ZhrLinkiProperties linki;

    @GetMapping("/eproba")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY','HARCERZ')")
    public String eproba() {
        return "redirect:" + linki.getEprobaUrl();
    }

    @GetMapping("/kategoryzacja")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public String kategoryzacja() {
        return "redirect:" + linki.getKategoryzacjaUrl();
    }
}