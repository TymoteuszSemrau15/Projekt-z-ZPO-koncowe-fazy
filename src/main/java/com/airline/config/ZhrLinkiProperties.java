package com.airline.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "zhr.linki")
public class ZhrLinkiProperties {

    private String eprobaUrl = "https://eproba.zhr.pl";
    private String kategoryzacjaUrl = "https://ekategoryzacja-nowa.zhr.pl/kategoryzacja";

    public String getEprobaUrl() {
        return eprobaUrl;
    }

    public void setEprobaUrl(String eprobaUrl) {
        this.eprobaUrl = https(eprobaUrl, "https://eproba.zhr.pl");
    }

    public String getKategoryzacjaUrl() {
        return kategoryzacjaUrl;
    }

    public void setKategoryzacjaUrl(String kategoryzacjaUrl) {
        this.kategoryzacjaUrl = https(kategoryzacjaUrl, "https://ekategoryzacja-nowa.zhr.pl/kategoryzacja");
    }

    private static String https(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String trimmed = value.trim();
        if (!trimmed.startsWith("https://")) {
            throw new IllegalArgumentException("Link zewnętrzny musi zaczynać się od https://");
        }
        return trimmed;
    }
}