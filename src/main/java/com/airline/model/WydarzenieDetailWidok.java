
package com.airline.model;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Rozszerzony DTO wydarzenia zawierający bloki, konspekty i materiały.
 * Używany przez GET /api/wydarzenia/{id}/szczegoly
 */
public record WydarzenieDetailWidok(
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
        OffsetDateTime createdAt,
        List<BlokCzasowyWidok> bloki,
        List<KonspektZajecWidok> konspektyBezBloku
) {
    public static WydarzenieDetailWidok of(WydarzenieWidok w,
                                           List<BlokCzasowyWidok> bloki,
                                           List<KonspektZajecWidok> konspektyBezBloku) {
        return new WydarzenieDetailWidok(
                w.id(), w.tytul(), w.opis(), w.typAkcji(),
                w.dataRozpoczecia(), w.dataZakonczenia(),
                w.miejsce(), w.informatorTekst(), w.zgodaWymagana(),
                w.utworzonePrzez(), w.mojStatus(), w.createdAt(),
                bloki, konspektyBezBloku
        );
    }
}