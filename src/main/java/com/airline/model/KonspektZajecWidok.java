
package com.airline.model;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Pełny DTO konspektu zajęć zwracany przez API.
 * Zawiera zagnieżdżone materiały dodatkowe.
 */
public record KonspektZajecWidok(
        Long id,
        Long blokId,
        Long wydarzenieId,
        Long autorId,
        String autorUsername,
        String tytul,
        String celZajec,
        String przebieg,
        String materialyTekst,
        String status,
        String uwagiWeryfikatora,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<MaterialDodatkowyWidok> materialy
) {
    public static KonspektZajecWidok of(KonspektZajec k) {
        return new KonspektZajecWidok(
                k.getId(), k.getBlokId(), k.getWydarzenieId(),
                k.getAutorId(), k.getAutorUsername(),
                k.getTytul(), k.getCelZajec(), k.getPrzebieg(),
                k.getMaterialyTekst(), k.getStatus(), k.getUwagiWeryfikatora(),
                k.getCreatedAt(), k.getUpdatedAt(),
                List.of()
        );
    }

    public static KonspektZajecWidok of(KonspektZajec k, List<MaterialDodatkowyWidok> materialy) {
        return new KonspektZajecWidok(
                k.getId(), k.getBlokId(), k.getWydarzenieId(),
                k.getAutorId(), k.getAutorUsername(),
                k.getTytul(), k.getCelZajec(), k.getPrzebieg(),
                k.getMaterialyTekst(), k.getStatus(), k.getUwagiWeryfikatora(),
                k.getCreatedAt(), k.getUpdatedAt(),
                materialy
        );
    }
}