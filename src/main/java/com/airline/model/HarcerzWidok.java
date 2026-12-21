package com.airline.model;

import java.time.OffsetDateTime;
import java.util.List;

public record HarcerzWidok(
        Long id,
        Long userId,
        String username,
        String imie,
        String miano,
        String nazwisko,
        String stopien,
        String funkcjaWDruzynie,
        String telefon,
        String telefonAwaryjny,
        Long zastepId,
        String zastepNazwa,
        Long rodzicId,
        Long przelozonyId,
        boolean oplaconeSkladki,
        List<ZgodaCzlonkowska> zgody,
        CharakterystykaHarcerza charakterystyka,
        OffsetDateTime createdAt
) {
    public static HarcerzWidok of(AppUser u, CharakterystykaHarcerza ch, List<ZgodaCzlonkowska> zgody) {
        return new HarcerzWidok(
                u.getId(),
                u.getId(),
                u.getUsername(),
                u.getImie(),
                u.getMiano(),
                u.getNazwisko(),
                u.getStopien(),
                u.getFunkcjaWDruzynie(),
                u.getTelefon(),
                u.getTelefonAwaryjny(),
                u.getZastepId(),
                u.getZastepNazwa(),
                u.getRodzicId(),
                u.getPrzelozonyId(),
                u.isOplaconeSkladki(),
                zgody,
                ch,
                u.getCreatedAt()
        );
    }
}