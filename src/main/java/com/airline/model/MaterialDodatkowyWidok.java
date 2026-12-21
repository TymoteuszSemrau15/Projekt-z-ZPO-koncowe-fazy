
package com.airline.model;

import java.time.OffsetDateTime;

/**
 * DTO materiału dodatkowego zwracane przez API.
 * Spłaszczone pola dla wszystkich typów (MAPA, KOD_QR, QUIZ, INNY).
 */
public record MaterialDodatkowyWidok(
        Long id,
        Long blokId,
        Long konspektId,
        String typ,
        String tytul,
        // MAPA
        String mapaLokalizacja,
        Integer mapaZoom,
        // KOD_QR
        String qrZawartosc,
        String qrOpis,
        // QUIZ
        String quizJson,
        // INNY
        String tresc,
        Long wygenerowanyPrzezId,
        String wygenerowanyPrzezUsername,
        OffsetDateTime createdAt
) {
    public static MaterialDodatkowyWidok of(MaterialDodatkowy m) {
        return new MaterialDodatkowyWidok(
                m.getId(), m.getBlokId(), m.getKonspektId(),
                m.getTyp(), m.getTytul(),
                m.getMapaLokalizacja(), m.getMapaZoom(),
                m.getQrZawartosc(), m.getQrOpis(),
                m.getQuizJson(), m.getTresc(),
                m.getWygenerowanyPrzezId(), m.getWygenerowanyPrzezUsername(),
                m.getCreatedAt()
        );
    }
}