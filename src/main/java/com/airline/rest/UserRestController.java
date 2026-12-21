package com.airline.rest;

import com.airline.model.UzytkownikWidok;
import com.airline.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/uzytkownicy")
@RequiredArgsConstructor
public class UserRestController {

    private final UserService userService;

    @GetMapping
    public List<UzytkownikWidok> lista() {
        return userService.listUsers().stream().map(UzytkownikWidok::of).toList();
    }

    @GetMapping(params = "rola")
    public List<UzytkownikWidok> listaPoRoli(@RequestParam("rola") String rola) {
        return userService.listUsersByRole(rola).stream().map(UzytkownikWidok::of).toList();
    }

    @GetMapping("/{id}")
    public UzytkownikWidok jeden(@PathVariable Long id) {
        return UzytkownikWidok.of(userService.getUser(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Long>> utworz(@RequestBody Map<String, String> body) {
        String role = firstNonBlank(body.get("rola"), body.get("role"));
        Long id = userService.adminCreateUser(
                body.get("username"),
                body.get("email"),
                body.get("password"),
                role);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", id));
    }

    @PatchMapping("/{id}/rola")
    public ResponseEntity<Void> zmienRole(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String role = firstNonBlank(body.get("rola"), body.get("role"));
        userService.changeRole(id, role);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/enabled")
    public ResponseEntity<Void> ustawEnabled(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        userService.setEnabled(id, Boolean.TRUE.equals(body.get("enabled")));
        return ResponseEntity.noContent().build();
    }

    /** PUT /api/admin/uzytkownicy/{id}/status  { "enabled": true|false } */
    @PutMapping("/{id}/status")
    public ResponseEntity<Void> ustawStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object raw = body.get("enabled");
        boolean enabled = raw instanceof Boolean b
                ? b
                : raw != null && Boolean.parseBoolean(raw.toString());
        userService.setEnabled(id, enabled);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/haslo")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> resetujHaslo(@PathVariable Long id, @RequestBody Map<String, String> body) {
        userService.changePassword(id, body.get("newPassword"));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> usun(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a;
        return b;
    }
}