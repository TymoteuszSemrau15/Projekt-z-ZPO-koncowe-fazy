package com.airline.model;

public record UzytkownikWidok(
        Long id,
        String username,
        String email,
        String role,
        String rola,
        boolean enabled
) {
    public static UzytkownikWidok of(AppUser user) {
        return new UzytkownikWidok(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                user.getRole(),
                user.isEnabled()
        );
    }
}