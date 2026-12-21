package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.Wydarzenie;
import com.airline.repository.WydarzenieRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class GoogleKalendarzService {

    private static final ZoneId WARSZAWA = ZoneId.of("Europe/Warsaw");

    private final GoogleCalendarClient google;
    private final WydarzenieRepository wydarzenieRepository;

    @Scheduled(initialDelay = 20_000, fixedDelay = 120_000)
    public void synchronizujWTle() {
        try {
            synchronizuj();
        } catch (Exception e) {
            log.warn("Sync Google w tle nieudany: {}", e.getMessage());
        }
    }

    public synchronized Map<String, Object> synchronizuj() {
        OffsetDateTime od = OffsetDateTime.now(WARSZAWA).minusDays(30);
        OffsetDateTime doKiedy = OffsetDateTime.now(WARSZAWA).plusDays(400);
        List<GoogleCalendarClient.GEvent> zGoogle = google.lista(od, doKiedy);

        Long autor = wydarzenieRepository.idAdmina()
                .orElseThrow(() -> new HttpException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Brak konta ADMIN, ktore mozna wpisac jako autora importu."));

        List<Map<String, Object>> nowe = new ArrayList<>();
        List<String> widziane = new ArrayList<>();
        int zaktualizowane = 0;

        for (GoogleCalendarClient.GEvent ev : zGoogle) {
            widziane.add(ev.id());
            var poUid = wydarzenieRepository.idPoGoogleUid(ev.id());
            if (poUid.isPresent()) {
                wydarzenieRepository.aktualizujZGoogle(
                        poUid.get(), ev.tytul(), ev.opis(), ev.miejsce(), ev.start(), ev.end());
                zaktualizowane++;
                continue;
            }
            var stare = wydarzenieRepository.idBezGooglePoTytuleIStarcie(ev.tytul(), ev.start());
            if (stare.isPresent()) {
                wydarzenieRepository.ustawGoogleUid(stare.get(), ev.id());
                wydarzenieRepository.aktualizujZGoogle(
                        stare.get(), ev.tytul(), ev.opis(), ev.miejsce(), ev.start(), ev.end());
                zaktualizowane++;
                continue;
            }
            Wydarzenie w = Wydarzenie.builder()
                    .tytul(ev.tytul())
                    .opis(ev.opis())
                    .typAkcji("INNE")
                    .dataRozpoczecia(ev.start())
                    .dataZakonczenia(ev.end())
                    .miejsce(ev.miejsce())
                    .zgodaWymagana(false)
                    .utworzonePrzezId(autor)
                    .googleUid(ev.id())
                    .wymagaDoprecyzowania(true)
                    .build();
            Long id = wydarzenieRepository.insert(w);
            Map<String, Object> widok = new LinkedHashMap<>();
            widok.put("id", id);
            widok.put("tytul", ev.tytul());
            widok.put("dataRozpoczecia", ev.start());
            widok.put("dataZakonczenia", ev.end());
            nowe.add(widok);
        }

        int usuniete = wydarzenieRepository.usunSpozaKalendarza(od, doKiedy, widziane);

        Map<String, Object> wynik = new LinkedHashMap<>();
        wynik.put("nowe", nowe);
        wynik.put("zaktualizowane", zaktualizowane);
        wynik.put("usuniete", usuniete);
        wynik.put("pobrano", zGoogle.size());
        wynik.put("tryb", "API");
        return wynik;
    }
}