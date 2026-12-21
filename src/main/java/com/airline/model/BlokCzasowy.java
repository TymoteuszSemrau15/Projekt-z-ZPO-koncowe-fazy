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
public class BlokCzasowy {

    private Long id;
    private Long wydarzenieId;
    private String nazwaBlobku;
    private String opis;
    private String szczegoly;
    private String priorytet;
    private String status;
    private Integer kolejnosc;
    private Long odpowiedzialnyId;
    private String odpowiedzialnyUsername;
    private OffsetDateTime terminOddania;
    private OffsetDateTime czasStart;
    private OffsetDateTime czasKoniec;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}