
package com.airline.model;

import lombok.*;

import java.time.OffsetDateTime;

/**
 * Konspekt zajęć / zbiórki powiązany z blokiem lub wydarzeniem.
 *
 * Pokrywa przypadki użycia z diagramu:
 *   - Zarządzanie zbiórką lub zajęciami (UC 12)
 *   - Extend: Stworzenie konspektu zajęć
 *   - UC 05: Zbiórki zastępów
 *   - UC 06: Zatwierdzenie konspektu zbiórki zastępu
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KonspektZajec {

    private Long id;

    /** Opcjonalne powiązanie z blokiem (może być null dla całego wydarzenia) */
    private Long blokId;

    /** Nadrzędne wydarzenie */
    private Long wydarzenieId;

    /** Autor – id twórcy konspektu */
    private Long autorId;

    /** Username autora – ładowany przez JOIN */
    private String autorUsername;

    private String tytul;

    /** Cel zajęć / zbiórki */
    private String celZajec;

    /** Szczegółowy przebieg */
    private String przebieg;

    /** Opis potrzebnych materiałów (tekstowy) */
    private String materialyTekst;

    /**
     * Status zatwierdzenia (UC 06).
     * Wartości: OCZEKUJACY | ZATWIERDZONY | DO_POPRAWY
     */
    private String status;

    /** Uwagi osoby weryfikującej (Extend: Zatwierdzenie konspektu) */
    private String uwagiWeryfikatora;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}