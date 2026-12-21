package com.airline.model;

import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Wpis historii przynależności: DOLACZENIE | ZMIANA_ZASTEPU | ZMIANA_FUNKCJI | ZMIANA_STOPNIA | ODEJSCIE | POWROT.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HistoriaPrzynaleznosci {
    private Long id;
    private Long harcerzId;
    private String typZdarzenia;
    private String opis;
    private LocalDate dataZdarzenia;
    private OffsetDateTime utworzono;
}