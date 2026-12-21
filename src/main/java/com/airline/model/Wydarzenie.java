package com.airline.model;

import lombok.Builder;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@Builder
public class Wydarzenie {
    private Long id;
    private String tytul;
    private String opis;
    private String typAkcji;
    private OffsetDateTime dataRozpoczecia;
    private OffsetDateTime dataZakonczenia;
    private String miejsce;
    private String informatorTekst;
    private boolean zgodaWymagana;
    private Long utworzonePrzezId;
    private String utworzonePrzez;
    private String mojStatus;
    private OffsetDateTime createdAt;
    private String googleUid;
    private boolean wymagaDoprecyzowania;
}