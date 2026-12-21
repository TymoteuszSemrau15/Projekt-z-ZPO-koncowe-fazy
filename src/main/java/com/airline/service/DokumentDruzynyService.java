package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.DokumentDruzyny;
import com.airline.model.DokumentDruzynyRequest;
import com.airline.model.DokumentDruzynyWidok;
import com.airline.repository.DokumentDruzynyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DokumentDruzynyService {

    private static final Set<String> DOZWOLONE_TYPY = Set.of(
            "PLAN_PRACY", "CHARAKTERYSTYKA", "INFORMATOR", "SPRAWOZDANIE", "INNY"
    );

    private final DokumentDruzynyRepository repo;
    private final HtmlDoPdf htmlDoPdf;

    public List<DokumentDruzynyWidok> lista(String typ, String q) {
        return repo.findAll(typ, q).stream()
                .map(DokumentDruzynyWidok::of)
                .toList();
    }

    public DokumentDruzynyWidok get(long id) {
        return DokumentDruzynyWidok.of(repo.findById(id)
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Dokument nie istnieje.")));
    }

    @Transactional
    public DokumentDruzynyWidok create(DokumentDruzynyRequest req, long userId) {
        validate(req);
        DokumentDruzyny d = DokumentDruzyny.builder()
                .tytul(req.tytul().trim())
                .trescHtml(htmlDoPdf.oczysc(req.trescHtml()))
                .typ(req.typ().trim().toUpperCase())
                .utworzonyPrzez(userId)
                .build();
        return DokumentDruzynyWidok.of(repo.insert(d));
    }

    @Transactional
    public DokumentDruzynyWidok update(long id, DokumentDruzynyRequest req) {
        validate(req);
        DokumentDruzyny existing = repo.findById(id)
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Dokument nie istnieje."));
        existing.setTytul(req.tytul().trim());
        existing.setTrescHtml(htmlDoPdf.oczysc(req.trescHtml()));
        existing.setTyp(req.typ().trim().toUpperCase());
        return DokumentDruzynyWidok.of(repo.update(existing));
    }

    @Transactional
    public void delete(long id) {
        if (!repo.delete(id)) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Dokument nie istnieje.");
        }
    }

    public byte[] generatePdf(long id) {
        DokumentDruzyny d = repo.findById(id)
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Dokument nie istnieje."));
        return htmlDoPdf.doPdf(d.getTytul(), d.getTrescHtml());
    }

    @Transactional
    public DokumentDruzynyWidok wczytajCharakterystykeDoPlanu(Long charakterystykaId, long userId) {
        String tresc;
        if (charakterystykaId != null) {
            DokumentDruzyny charakt = repo.findById(charakterystykaId)
                    .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Charakterystyka nie istnieje."));
            if (!"CHARAKTERYSTYKA".equals(charakt.getTyp())) {
                throw new HttpException(HttpStatus.BAD_REQUEST, "Podany dokument nie jest charakterystyką.");
            }
            tresc = charakt.getTrescHtml() == null ? "" : charakt.getTrescHtml();
        } else {
            tresc = "<p><em>(Brak wczytanej charakterystyki – uzupełnij ręcznie)</em></p>";
        }
        tresc += """
            <h2>Harmonogram</h2>
            <table>
              <thead><tr><th>Miesiąc</th><th>Działania</th><th>Odpowiedzialny</th></tr></thead>
              <tbody>
                <tr><td>Wrzesień</td><td></td><td></td></tr>
                <tr><td>Październik</td><td></td><td></td></tr>
                <tr><td>Listopad</td><td></td><td></td></tr>
              </tbody>
            </table>
            <h2>Uwagi</h2>
            <p></p>
            """;
        DokumentDruzyny plan = DokumentDruzyny.builder()
                .tytul("Plan pracy – " + java.time.OffsetDateTime.now().getYear())
                .trescHtml(htmlDoPdf.oczysc(tresc))
                .typ("PLAN_PRACY")
                .utworzonyPrzez(userId)
                .build();
        return DokumentDruzynyWidok.of(repo.insert(plan));
    }

    private void validate(DokumentDruzynyRequest req) {
        if (req.tytul() == null || req.tytul().isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Tytuł jest wymagany.");
        }
        String typ = req.typ() != null ? req.typ().trim().toUpperCase() : "";
        if (!DOZWOLONE_TYPY.contains(typ)) {
            throw new HttpException(HttpStatus.BAD_REQUEST,
                    "Niedozwolony typ. Dozwolone: " + DOZWOLONE_TYPY);
        }
    }
}