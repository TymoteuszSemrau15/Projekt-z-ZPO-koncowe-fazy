package com.airline.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrzedmiotMagazynowy {
    private Long id;
    private Long magazynId;
    private String nazwa;
    private String kategoria;
    private String opisMiejsca;
    private BigDecimal szacowanaWartosc;
    private LocalDateTime utworzono;
}