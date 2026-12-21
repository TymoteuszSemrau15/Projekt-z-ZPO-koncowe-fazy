package com.airline.model;

import java.time.OffsetDateTime;

public record WydarzenieWidok(
        Long id,
        String tytul,
        String opis,
        String typAkcji,
        OffsetDateTime dataRozpoczecia,
        OffsetDateTime dataZakonczenia,
        String miejsce,
        String informatorTekst,
        boolean zgodaWymagana,
        String utworzonePrzez,
        String mojStatus,
        OffsetDateTime createdAt
) {
    public static WydarzenieWidok of(Wydarzenie w) {
        return new WydarzenieWidok(
                w.getId(), w.getTytul(), w.getOpis(), w.getTypAkcji(),
                w.getDataRozpoczecia(), w.getDataZakonczenia(), w.getMiejsce(),
                w.getInformatorTekst(), w.isZgodaWymagana(), w.getUtworzonePrzez(),
                w.getMojStatus(), w.getCreatedAt());
    }
}