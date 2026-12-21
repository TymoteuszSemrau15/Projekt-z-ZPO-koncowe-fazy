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
public class Powiadomienie {
    private Long id;
    private Long odbiorcaId;
    private String typ;
    private String tytul;
    private String tresc;
    private String powiazanieTyp;
    private Long powiazanieId;
    private boolean przeczytane;
    private OffsetDateTime utworzono;
}