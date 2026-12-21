package com.airline.model;

import java.time.OffsetDateTime;

public record DokumentDruzynyWidok(
        Long id,
        String tytul,
        String trescHtml,
        String typ,
        Long utworzonyPrzez,
        String utworzonyPrzezUsername,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        String podglad
) {
    public static DokumentDruzynyWidok of(DokumentDruzyny d) {
        return new DokumentDruzynyWidok(
                d.getId(),
                d.getTytul(),
                d.getTrescHtml(),
                d.getTyp(),
                d.getUtworzonyPrzez(),
                d.getUtworzonyPrzezUsername(),
                d.getCreatedAt(),
                d.getUpdatedAt(),
                zbudujPodglad(d.getTrescHtml())
        );
    }

    private static String zbudujPodglad(String html) {
        if (html == null || html.isBlank()) {
            return "(brak treści)";
        }
        String tekst = html
                .replaceAll("(?is)<span[^>]*class=\"[^\"]*doc-img-toolbar[^\"]*\"[^>]*>.*?</span>", " ")
                .replaceAll("(?is)<span[^>]*class=\"[^\"]*doc-img-handle[^\"]*\"[^>]*>.*?</span>", " ")
                .replaceAll("(?is)<span[^>]*class=\"[^\"]*doc-img-wrap[^\"]*\"[^>]*>.*?</span>", " ")
                .replaceAll("(?i)<img[^>]*>", " ")
                .replaceAll("(?i)<br\\s*/?>", " ")
                .replaceAll("(?i)</(p|h[1-6]|li|div|tr)>", " ")
                .replaceAll("<[^>]+>", " ")
                .replace("&amp;nbsp;", " ")
                .replace("&nbsp;", " ")
                .replace('\u00a0', ' ')
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replaceAll("[⬅➡↔←→⇄⇅⇤⇥▢□✕×✖]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (tekst.length() > 220) {
            return tekst.substring(0, 220) + "…";
        }
        return tekst;
    }
}