package com.airline.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Set;
import java.util.stream.Collectors;

@ControllerAdvice
public class NavModelAdvice {

    @ModelAttribute("currentUser")
    public String currentUser(Authentication auth) {
        return logged(auth) ? auth.getName() : "";
    }

    @ModelAttribute("currentRole")
    public String currentRole(Authentication auth) {
        if (!logged(auth)) return "";
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(r -> r.replaceFirst("^ROLE_", ""))
                .findFirst().orElse("");
    }

    @ModelAttribute("canManageUsers")
    public boolean canManageUsers(Authentication auth) {
        return hasAny(auth, "ADMIN", "DRUZYNOWY");
    }

    @ModelAttribute("canManageEvents")
    public boolean canManageEvents(Authentication auth) {
        return hasAny(auth, "ADMIN", "DRUZYNOWY", "KADROWICZ");
    }

    @ModelAttribute("canManageKadra")
    public boolean canManageKadra(Authentication auth) {
        return hasAny(auth, "ADMIN", "DRUZYNOWY", "KADROWICZ");
    }

    @ModelAttribute("canManageZastep")
    public boolean canManageZastep(Authentication auth) {
        return hasAny(auth, "ADMIN", "DRUZYNOWY", "KADROWICZ", "ZASTEPOWY");
    }

    @ModelAttribute("isAdmin")
    public boolean isAdmin(Authentication auth) {
        return hasAny(auth, "ADMIN");
    }

    private static boolean logged(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName());
    }

    private static boolean hasAny(Authentication auth, String... roles) {
        if (!logged(auth)) return false;
        Set<String> have = auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        for (String role : roles) {
            if (have.contains("ROLE_" + role)) return true;
        }
        return false;
    }
}