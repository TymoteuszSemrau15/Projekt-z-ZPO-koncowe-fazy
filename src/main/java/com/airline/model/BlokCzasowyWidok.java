package com.airline.model;

import java.time.OffsetDateTime;
import java.util.List;

public record BlokCzasowyWidok(
        Long id,
        Long wydarzenieId,
        String nazwaBlobku,
        String opis,
        String szczegoly,
        String priorytet,
        String status,
        Integer kolejnosc,
        Long odpowiedzialnyId,
        String odpowiedzialnyUsername,
        OffsetDateTime terminOddania,
        OffsetDateTime czasStart,
        OffsetDateTime czasKoniec,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<KonspektWidok> konspekty,
        List<MaterialWidok> materialy
) {
    public static BlokCzasowyWidok of(BlokCzasowy b) {
        return of(b, List.of(), List.of());
    }

    public static BlokCzasowyWidok of(BlokCzasowy b,
                                      List<KonspektWidok> konspekty,
                                      List<MaterialWidok> materialy) {
        return new BlokCzasowyWidok(
                b.getId(), b.getWydarzenieId(), b.getNazwaBlobku(),
                b.getOpis(), b.getSzczegoly(), b.getPriorytet(),
                b.getStatus(), b.getKolejnosc(),
                b.getOdpowiedzialnyId(), b.getOdpowiedzialnyUsername(),
                b.getTerminOddania(), b.getCzasStart(), b.getCzasKoniec(),
                b.getCreatedAt(), b.getUpdatedAt(),
                konspekty, materialy
        );
    }

    public record KonspektWidok(
            Long id, String tytul, String status,
            String autorUsername, OffsetDateTime createdAt
    ) {
        public static KonspektWidok of(KonspektZajec k) {
            return new KonspektWidok(k.getId(), k.getTytul(), k.getStatus(),
                    k.getAutorUsername(), k.getCreatedAt());
        }
    }

    public record MaterialWidok(
            Long id, String typ, String tytul, OffsetDateTime createdAt
    ) {
        public static MaterialWidok of(MaterialDodatkowy m) {
            return new MaterialWidok(m.getId(), m.getTyp(), m.getTytul(), m.getCreatedAt());
        }
    }
}