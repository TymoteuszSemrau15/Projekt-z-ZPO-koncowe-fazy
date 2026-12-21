package com.airline.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DomainWebController {

    @GetMapping("/zastepy")
    public String zastepy() {
        return "zastepy";
    }

    @GetMapping("/harcerze")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public String harcerze() {
        return "harcerze";
    }

    @GetMapping("/sprawnosci")
    public String sprawnosci() {
        return "sprawnosci";
    }

    @GetMapping("/proby")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY','HARCERZ')")
    public String proby() {
        return "proby";
    }

    @GetMapping("/rozkazy")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public String rozkazy() {
        return "rozkazy";
    }

    @GetMapping("/magazyn")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public String magazyn() {
        return "magazyn";
    }

    @GetMapping("/pomysly")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public String pomysly() {
        return "pomysly";
    }

    @GetMapping("/dokumenty")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
    public String dokumenty() {
        return "dokumenty";
    }


    @GetMapping("/konspekty")
    @PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ','ZASTEPOWY')")
    public String konspekty() {
        return "konspekty";
    }



}