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
public class Rozkaz {
    private Long id;
    private Long tworcaId;
    private String tworcaUsername;
    private LocalDate dataUtworzenia;
    private String jednostka;
    private String numerRozkazu;
    private String miejsce;
    private String preambula;
    private String podpisInstruktora;
    private LocalDateTime utworzono;
}