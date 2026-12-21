package com.airline.rest;

import com.airline.exception.HttpException;
import com.airline.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Obsługa uwierzytelniania i rejestracji (UC 08: Tworzenie nowego konta).
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthRestController {

    private final AuthenticationManager authenticationManager;
    private final UserService userService;

    /**
     * POST /api/auth/login
     * Body: {"username": "...", "password": "..."}
     * Zwraca sesję (ciasteczko JSESSIONID w nagłówku Set-Cookie).
     */
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody Map<String, String> body,
            HttpServletRequest request) {

        String username = body.get("username");
        String password = body.get("password");

        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password));

            SecurityContext sc = SecurityContextHolder.createEmptyContext();
            sc.setAuthentication(auth);
            SecurityContextHolder.setContext(sc);
            request.getSession(true).setAttribute(
                    HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, sc);

            return ResponseEntity.ok(Map.of(
                    "message", "Zalogowano pomyślnie.",
                    "username", auth.getName(),
                    "role", auth.getAuthorities().iterator().next().getAuthority()
                            .replace("ROLE_", "")));

        } catch (BadCredentialsException e) {
            throw new HttpException(HttpStatus.UNAUTHORIZED, "Nieprawidłowa nazwa użytkownika lub hasło.");
        } catch (LockedException e) {
            throw new HttpException(HttpStatus.LOCKED,
                    "Konto jest zablokowane z powodu zbyt wielu nieudanych prób logowania. Spróbuj ponownie za 15 minut.");
        } catch (DisabledException e) {
            throw new HttpException(HttpStatus.FORBIDDEN,
                    "Konto oczekuje na zatwierdzenie przez admina lub drużynowego.");
        }
    }

    /**
     * POST /api/auth/logout
     */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) {

        if (authentication != null) {
            new SecurityContextLogoutHandler().logout(request, response, authentication);
        }
        return ResponseEntity.ok(Map.of("message", "Wylogowano pomyślnie."));
    }

    /**
     * GET /api/auth/me — dane aktualnie zalogowanego użytkownika.
     */
    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(Map.of(
                "username", userDetails.getUsername(),
                "role", userDetails.getAuthorities().iterator().next().getAuthority()
                        .replace("ROLE_", ""),
                "enabled", userDetails.isEnabled()));
    }

    /**
     * POST /api/auth/register — UC 08: Tworzenie nowego konta.
     * Tworzy konto z rolą GOSC i enabled=false (oczekuje na zatwierdzenie).
     * Body: {"username": "...", "email": "...", "password": "...", "passwordConfirm": "..."}
     */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, String> body) {
        String username        = body.get("username");
        String email           = body.get("email");
        String password        = body.get("password");
        String passwordConfirm = body.get("passwordConfirm");

        if (password == null || !password.equals(passwordConfirm)) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Hasła nie są identyczne.");
        }

        Long id = userService.register(username, email, password);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", id,
                "message", "Konto zostało utworzone i oczekuje na zatwierdzenie przez admina lub drużynowego."));
    }
}