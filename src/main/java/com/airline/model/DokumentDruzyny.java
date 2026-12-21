package com.airline.model;

import lombok.*;
import java.time.OffsetDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DokumentDruzyny {
    private Long id;
    private String tytul;
    private String trescHtml;
    private String typ;
    private Long utworzonyPrzez;
    private String utworzonyPrzezUsername; // JOIN
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}