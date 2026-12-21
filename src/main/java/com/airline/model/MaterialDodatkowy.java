
package com.airline.model;

import lombok.*;

import java.time.OffsetDateTime;

/**
 * Materiał dodatkowy generowany do bloku lub konspektu.
 *
 * Pokrywa przypadki użycia z diagramu (Extend od "Wygenerowanie dodatkowych materiałów"):
 *   - Extend: Wygenerowanie mapek         → typ = MAPA
 *   - Extend: Wygenerowanie kodu QR       → typ = KOD_QR
 *   - Extend: Wygenerowanie quizu         → typ = QUIZ
 *   - Typ INNY obsługuje dowolne materiały
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MaterialDodatkowy {

    private Long id;

    /** Opcjonalne powiązanie z blokiem */
    private Long blokId;

    /** Opcjonalne powiązanie z konspektem */
    private Long konspektId;

    /**
     * Typ materiału.
     * Wartości: MAPA | KOD_QR | QUIZ | INNY
     */
    private String typ;

    private String tytul;

    // ---- Pola dla MAPA ----
    /** Opis lokalizacji lub współrzędne GPS "52.2297,21.0122" */
    private String mapaLokalizacja;
    /** Zoom mapy (domyślnie 15) */
    private Integer mapaZoom;

    // ---- Pola dla KOD_QR ----
    /** URL lub tekst do zakodowania w QR */
    private String qrZawartosc;
    /** Opcjonalny opis, co oznacza kod */
    private String qrOpis;

    // ---- Pola dla QUIZ ----
    /**
     * JSON z pytaniami quizu.
     * Format: [ { "pytanie": "...", "odpowiedzi": ["A","B","C"], "poprawna": 0 }, ... ]
     */
    private String quizJson;

    // ---- Pola dla INNY ----
    private String tresc;

    private Long wygenerowanyPrzezId;
    private String wygenerowanyPrzezUsername;

    private OffsetDateTime createdAt;
}