package com.airline.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RozkazKategoria {
    private Long id;
    private Long rozkazId;
    private String nazwa;
    private String tresc;
    @Builder.Default
    private int kolejnosc = 0;
}