package com.airline.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProbaNaStopien {
    private Long id;
    private Long harcerzId;
    private String harcerzUsername;
    private Long opiekunId;
    private String opiekunUsername;
    private String stopien;
    private LocalDateTime dataUtworzenia;
    private LocalDate przewidywanyTerminZakonczenia;
    private String uwagiOpiekuna;
    @Builder.Default
    private boolean ukonczona = false;
    private LocalDate dataUkonczenia;
}