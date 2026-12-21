package com.airline.service;

import com.airline.exception.HttpException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Service
public class GoogleCalendarClient {

    public record GEvent(
            String id,
            String tytul,
            String opis,
            String miejsce,
            OffsetDateTime start,
            OffsetDateTime end
    ) {}

    private static final ZoneId WARSZAWA = ZoneId.of("Europe/Warsaw");
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String SCOPE = "https://www.googleapis.com/auth/calendar";

    private final ObjectMapper json;
    private final HttpClient http;
    private final String calendarId;
    private final String kontoJson;

    private PrivateKey privateKey;
    private String clientEmail;
    private String accessToken;
    private Instant tokenWaznyDo = Instant.EPOCH;

    public GoogleCalendarClient(
            ObjectMapper json,
            @Value("${zhr.google.calendar-id}") String calendarId,
            @Value("${zhr.google.service-account-json:}") String kontoJson) {
        this.json = json;
        this.calendarId = calendarId == null ? "" : calendarId.trim();
        this.kontoJson = kontoJson == null ? "" : kontoJson.trim();
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public List<GEvent> lista(OffsetDateTime od, OffsetDateTime doKiedy) {
        String page = null;
        List<GEvent> wynik = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String url = "https://www.googleapis.com/calendar/v3/calendars/"
                    + enc(calendarId)
                    + "/events?singleEvents=true&orderBy=startTime&showDeleted=false&maxResults=250"
                    + "&timeMin=" + enc(od.toString())
                    + "&timeMax=" + enc(doKiedy.toString());
            if (page != null) url += "&pageToken=" + enc(page);
            JsonNode body = call("GET", url, null);
            for (JsonNode item : body.withArray("items")) {
                if ("cancelled".equalsIgnoreCase(item.path("status").asText())) continue;
                String summary = item.path("summary").asText("").trim();
                if (summary.isEmpty()) continue;
                OffsetDateTime start = czas(item.get("start"), false);
                OffsetDateTime end = czas(item.get("end"), true);
                if (start == null) continue;
                if (end == null || !end.isAfter(start)) end = start.plusHours(1);
                String opis = tekst(item, "description");
                String miejsce = tekst(item, "location");
                if (miejsce != null && miejsce.length() > 255) miejsce = miejsce.substring(0, 255);
                if (summary.length() > 200) summary = summary.substring(0, 200);
                wynik.add(new GEvent(item.path("id").asText(), summary, opis, miejsce, start, end));
            }
            if (!body.hasNonNull("nextPageToken")) break;
            page = body.get("nextPageToken").asText();
        }
        return wynik;
    }

    public String utworz(String tytul, String opis, String miejsce, OffsetDateTime start, OffsetDateTime end) {
        String url = "https://www.googleapis.com/calendar/v3/calendars/" + enc(calendarId) + "/events";
        JsonNode body = call("POST", url, wydarzenieJson(tytul, opis, miejsce, start, end));
        String id = body.path("id").asText("");
        if (id.isBlank()) {
            throw new HttpException(HttpStatus.BAD_GATEWAY, "Google nie zwrocilo id wydarzenia.");
        }
        return id;
    }

    public void aktualizuj(String eventId, String tytul, String opis, String miejsce,
                           OffsetDateTime start, OffsetDateTime end) {
        String url = "https://www.googleapis.com/calendar/v3/calendars/"
                + enc(calendarId) + "/events/" + enc(eventId);
        call("PATCH", url, wydarzenieJson(tytul, opis, miejsce, start, end));
    }

    public void usun(String eventId) {
        if (eventId == null || eventId.isBlank()) return;
        String url = "https://www.googleapis.com/calendar/v3/calendars/"
                + enc(calendarId) + "/events/" + enc(eventId);
        int status = callStatus("DELETE", url, null);
        if (status == 404 || status == 410) return;
        if (status >= 300) {
            throw new HttpException(HttpStatus.BAD_GATEWAY, "Nie udalo sie usunac wydarzenia w Google (" + status + ").");
        }
    }

    private ObjectNode wydarzenieJson(String tytul, String opis, String miejsce,
                                      OffsetDateTime start, OffsetDateTime end) {
        ObjectNode node = json.createObjectNode();
        node.put("summary", tytul);
        node.put("description", opis == null ? "" : opis);
        node.put("location", miejsce == null ? "" : miejsce);
        node.set("start", punkt(start));
        node.set("end", punkt(end));
        return node;
    }

    private ObjectNode punkt(OffsetDateTime czas) {
        ObjectNode node = json.createObjectNode();
        node.put("dateTime", czas.atZoneSameInstant(WARSZAWA).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        node.put("timeZone", "Europe/Warsaw");
        return node;
    }

    private OffsetDateTime czas(JsonNode node, boolean koniecCalodniowy) {
        if (node == null || node.isNull()) return null;
        if (node.hasNonNull("dateTime")) {
            return OffsetDateTime.parse(node.get("dateTime").asText());
        }
        if (node.hasNonNull("date")) {
            LocalDate day = LocalDate.parse(node.get("date").asText());
            if (koniecCalodniowy) day = day.minusDays(1);
            return day.atTime(koniecCalodniowy ? 23 : 0, koniecCalodniowy ? 59 : 0)
                    .atZone(WARSZAWA).toOffsetDateTime();
        }
        return null;
    }

    private static String tekst(JsonNode item, String pole) {
        if (!item.hasNonNull(pole)) return null;
        String v = item.get(pole).asText("").trim();
        return v.isEmpty() ? null : v;
    }

    private JsonNode call(String method, String url, ObjectNode body) {
        HttpResponse<String> response = wyslij(method, url, body);
        if (response.statusCode() >= 300) {
            throw new HttpException(HttpStatus.BAD_GATEWAY, bladGoogle(response.statusCode(), response.body()));
        }
        try {
            if (response.body() == null || response.body().isBlank()) return json.createObjectNode();
            return json.readTree(response.body());
        } catch (Exception e) {
            throw new HttpException(HttpStatus.BAD_GATEWAY, "Nieczytelna odpowiedz Google Calendar.");
        }
    }

    private int callStatus(String method, String url, ObjectNode body) {
        return wyslij(method, url, body).statusCode();
    }

    private HttpResponse<String> wyslij(String method, String url, ObjectNode body) {
        sprawdzKonfiguracje();
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(25))
                    .header("Authorization", "Bearer " + token())
                    .header("Accept", "application/json");
            if ("GET".equals(method)) {
                b.GET();
            } else if ("DELETE".equals(method)) {
                b.DELETE();
            } else {
                b.header("Content-Type", "application/json; charset=UTF-8");
                byte[] raw = body == null ? new byte[0] : json.writeValueAsBytes(body);
                b.method(method, HttpRequest.BodyPublishers.ofByteArray(raw));
            }
            return http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpException e) {
            throw e;
        } catch (Exception e) {
            throw new HttpException(HttpStatus.BAD_GATEWAY, "Brak polaczenia z Google Calendar: " + e.getMessage());
        }
    }

    private String bladGoogle(int status, String body) {
        String msg = "";
        try {
            JsonNode n = json.readTree(body == null ? "" : body);
            msg = n.path("error").path("message").asText("");
        } catch (Exception ignored) {
            msg = "";
        }
        if (status == 403 || status == 404) {
            return "Google odrzucilo dostep (" + status + "). Udostepnij kalendarz kontu uslugi z prawem edycji. " + msg;
        }
        return "Google Calendar zwrocilo " + status + (msg.isBlank() ? "" : ": " + msg);
    }

    private void sprawdzKonfiguracje() {
        if (calendarId.isBlank() || kontoJson.isBlank()) {
            throw new HttpException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Uzupelnij zhr.google.calendar-id i zhr.google.service-account-json.");
        }
        if (!Files.isRegularFile(Path.of(kontoJson))) {
            throw new HttpException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Nie ma pliku klucza konta uslugi: " + kontoJson);
        }
    }

    private synchronized String token() throws Exception {
        if (accessToken != null && Instant.now().isBefore(tokenWaznyDo)) return accessToken;
        wczytajKlucz();
        String assertion = jwt();
        String form = "grant_type=" + enc("urn:ietf:params:oauth:grant-type:jwt-bearer")
                + "&assertion=" + enc(assertion);
        HttpRequest request = HttpRequest.newBuilder(URI.create(TOKEN_URL))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() >= 300) {
            throw new HttpException(HttpStatus.BAD_GATEWAY, bladGoogle(response.statusCode(), response.body()));
        }
        JsonNode body = json.readTree(response.body());
        accessToken = body.path("access_token").asText("");
        int sekund = body.path("expires_in").asInt(3600);
        tokenWaznyDo = Instant.now().plusSeconds(Math.max(60, sekund - 60));
        if (accessToken.isBlank()) {
            throw new HttpException(HttpStatus.BAD_GATEWAY, "Google nie zwrocilo access tokenu.");
        }
        return accessToken;
    }

    private void wczytajKlucz() throws Exception {
        if (privateKey != null) return;
        JsonNode node = json.readTree(Files.readString(Path.of(kontoJson)));
        clientEmail = node.path("client_email").asText("");
        String pem = node.path("private_key").asText("");
        if (clientEmail.isBlank() || pem.isBlank()) {
            throw new HttpException(HttpStatus.SERVICE_UNAVAILABLE, "Plik JSON konta uslugi nie ma client_email albo private_key.");
        }
        String b64 = pem.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        byte[] pkcs8 = Base64.getDecoder().decode(b64);
        privateKey = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
    }

    private String jwt() throws Exception {
        long teraz = Instant.now().getEpochSecond();
        String header = b64("{\"alg\":\"RS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        ObjectNode claim = json.createObjectNode();
        claim.put("iss", clientEmail);
        claim.put("scope", SCOPE);
        claim.put("aud", TOKEN_URL);
        claim.put("iat", teraz);
        claim.put("exp", teraz + 3600);
        String payload = b64(json.writeValueAsBytes(claim));
        String unsigned = header + "." + payload;
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey);
        signature.update(unsigned.getBytes(StandardCharsets.UTF_8));
        return unsigned + "." + b64(signature.sign());
    }

    private static String b64(byte[] data) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}