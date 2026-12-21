package com.airline.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Sprawnosc {
    private Long id;
    @Builder.Default
    private int liczbaGwiazdek = 0;
    private String nazwa;
    private String dzial;
    private String wzorDoWyszycia;
    private String zadaniaDoZrealizowania;
}