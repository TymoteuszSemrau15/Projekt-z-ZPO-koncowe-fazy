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
public class Magazyn {
    private Long id;
    private Long kwatermistrzId;
    private String kwatermistrzUsername;
    private String kwatermistrzImie;
    private String kwatermistrzMiano;
    private String kwatermistrzNazwisko;
    private String kwatermistrzNazwa;
    private String nazwa;
    private LocalDateTime utworzono;
}