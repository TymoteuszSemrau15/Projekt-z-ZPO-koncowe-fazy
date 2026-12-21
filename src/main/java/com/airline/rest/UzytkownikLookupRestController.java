package com.airline.rest;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/uzytkownicy")
@RequiredArgsConstructor
public class UzytkownikLookupRestController {
    private final JdbcTemplate jdbcTemplate;

    public record UzytkownikOpcja(Long id, String username, String role) {}

    @GetMapping("/wyszukaj")
    @PreAuthorize("isAuthenticated()")
    public List<UzytkownikOpcja> wyszukaj(@RequestParam(name="q", defaultValue="") String query) {
        String fraza = query == null ? "" : query.trim();
        if (fraza.length() < 2) return List.of();

        return jdbcTemplate.query(
                "SELECT id, username, role FROM app_user WHERE enabled = TRUE AND LOWER(username) LIKE LOWER(?) ORDER BY username LIMIT 15",
                (rs, rowNum) -> new UzytkownikOpcja(rs.getLong("id"), rs.getString("username"), rs.getString("role")),
                "%" + fraza + "%"
        );
    }
}
