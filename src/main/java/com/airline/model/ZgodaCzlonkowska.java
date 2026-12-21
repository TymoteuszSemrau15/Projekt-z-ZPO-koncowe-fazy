package com.airline.model;

import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Zgoda typu CZLONKOWSKA | RODO | WIZERUNEK | MEDYCZNA | INNA.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ZgodaCzlonkowska {
    private Long id;
    private Long harcerzId;
    private String typ;
    private String tresc;
    private String plikUrl;
    @Builder.Default
    private boolean dostarczona = false;
    private LocalDate dataDostarczenia;
    private OffsetDateTime createdAt;
}