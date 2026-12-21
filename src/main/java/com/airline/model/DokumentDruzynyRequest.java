package com.airline.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DokumentDruzynyRequest(
        @NotBlank @Size(max = 300) String tytul,
        String trescHtml,
        @NotBlank String typ
) {}