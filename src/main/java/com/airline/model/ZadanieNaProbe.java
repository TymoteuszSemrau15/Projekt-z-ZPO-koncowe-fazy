package com.airline.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ZadanieNaProbe {
    private Long id;
    private Long probaId;
    private String rodzajZadania;
    private String trescZadania;
    private String wyznacznikRealizacji;
    private LocalDate przewidywanyTermin;
    @Builder.Default
    private boolean ukonczone = false;
    @Builder.Default
    private boolean zgloszoneDoZatwierdzenia = false;
    @Builder.Default
    private boolean zatwierdzone = false;
}