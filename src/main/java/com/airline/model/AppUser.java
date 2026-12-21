package com.airline.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppUser {
    private Long id;
    private String username;
    private String email;
    private String passwordHash;
    private String role;
    @Builder.Default
    private boolean enabled = true;

    private String imie;
    private String miano;
    private String nazwisko;
    private String stopien;
    private String funkcjaWDruzynie;
    private String telefon;
    private String telefonAwaryjny;

    private Long rodzicId;
    private Long przelozonyId;
    private Long zastepId;
    private String zastepNazwa;
    private Long charakterystykaHarcerzaId;
    @Builder.Default
    private boolean oplaconeSkladki = false;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}