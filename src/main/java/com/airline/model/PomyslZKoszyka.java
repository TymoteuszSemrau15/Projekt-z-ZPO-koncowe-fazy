package com.airline.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PomyslZKoszyka {
    private Long id;
    @Builder.Default
    private int priorytet = 0;
    private String dziedzina;
    private String dzial;
    private Long autorId;
    private String autorUsername;
    private String temat;
    private String tresc;
    private Integer przewidywanyCzas;
    private String zalecanyOkres;
    private LocalDateTime utworzono;
    @Builder.Default
    private List<Long> zrealizowaneZastepy = new ArrayList<>();
}