package com.airline.model;

import lombok.*;

import java.time.OffsetDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CharakterystykaHarcerza {
    private Long id;
    private Long harcerzId;
    private String tresc;
    private String mocneStrony;
    private String slabeStrony;
    private String zalecenia;
    private Long utworzonaPrzez;
    private String utworzonaPrzezUsername; // JOIN
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}