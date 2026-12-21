package com.airline.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Zastep {
    private Long id;
    private String nazwa;
    private String listaObrzedow;
    private String terminZbiorek;
    private String listaZrealizowanychZbiorek;
    private LocalDateTime utworzono;
    private String zdjecie;
    private Long zastepowyId;
}