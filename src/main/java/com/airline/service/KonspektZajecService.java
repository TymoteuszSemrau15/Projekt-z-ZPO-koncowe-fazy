package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.KonspektZajec;
import com.airline.model.KonspektZajecWidok;
import com.airline.model.MaterialDodatkowyWidok;
import com.airline.repository.KonspektZajecRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class KonspektZajecService {

    private static final Set<String> STATUSY_DECYZJI = Set.of("ZATWIERDZONY", "DO_POPRAWY");

    private final KonspektZajecRepository repo;
    private final MaterialDodatkowyService materialy;
    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;

    @Transactional(readOnly = true)
    public List<KonspektZajecWidok> listaWydarzenia(Long wydarzenieId) {
        aktor.wymagaj();
        requireWydarzenie(wydarzenieId);
        return repo.findByWydarzenieId(wydarzenieId).stream().map(this::widok).toList();
    }

    @Transactional(readOnly = true)
    public List<KonspektZajecWidok> listaBloku(Long blokId) {
        aktor.wymagaj();
        return repo.findByBlokId(blokId).stream().map(this::widok).toList();
    }

    @Transactional(readOnly = true)
    public List<KonspektZajecWidok> oczekujace(Long wydarzenieId) {
        aktor.kadra();
        return repo.findOczekujace(wydarzenieId).stream().map(this::widok).toList();
    }

    @Transactional(readOnly = true)
    public KonspektZajecWidok get(Long id) {
        aktor.wymagaj();
        return widok(require(id));
    }

    @Transactional
    public KonspektZajecWidok utworz(Long wydarzenieId, Long blokId, String tytul,
                                     String celZajec, String przebieg, String materialyTekst) {
        aktor.kadraLubZastepowy();
        requireWydarzenie(wydarzenieId);
        if (blokId != null) {
            requireBlokWWydarzeniu(blokId, wydarzenieId);
        }
        if (tytul == null || tytul.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Tytuł konspektu jest wymagany.");
        }
        KonspektZajec k = KonspektZajec.builder()
                .wydarzenieId(wydarzenieId)
                .blokId(blokId)
                .autorId(aktor.wymagaj().getId())
                .tytul(tytul.trim())
                .celZajec(blank(celZajec))
                .przebieg(blank(przebieg))
                .materialyTekst(blank(materialyTekst))
                .status("OCZEKUJACY")
                .build();
        Long id = repo.insert(k);
        return get(id);
    }

    @Transactional
    public KonspektZajecWidok aktualizuj(Long id, String tytul, String celZajec,
                                         String przebieg, String materialyTekst) {
        KonspektZajec k = require(id);
        mozeEdytowac(k);
        if ("ZATWIERDZONY".equals(k.getStatus()) && !aktor.kadraZalogowana()) {
            throw new HttpException(HttpStatus.CONFLICT, "Zatwierdzonego konspektu nie edytuje zastępowy.");
        }
        if (tytul == null || tytul.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Tytuł konspektu jest wymagany.");
        }
        k.setTytul(tytul.trim());
        k.setCelZajec(blank(celZajec));
        k.setPrzebieg(blank(przebieg));
        k.setMaterialyTekst(blank(materialyTekst));
        repo.update(k);
        return get(id);
    }

    @Transactional
    public KonspektZajecWidok decyduj(Long id, String status, String uwagi) {
        aktor.kadra();
        require(id);
        if (status == null || !STATUSY_DECYZJI.contains(status)) {
            throw new HttpException(HttpStatus.BAD_REQUEST,
                    "Status decyzji: ZATWIERDZONY albo DO_POPRAWY.");
        }
        repo.zatwierdz(id, status, blank(uwagi));
        return get(id);
    }

    @Transactional
    public void usun(Long id) {
        KonspektZajec k = require(id);
        mozeEdytowac(k);
        repo.delete(id);
    }

    private KonspektZajecWidok widok(KonspektZajec k) {
        List<MaterialDodatkowyWidok> mat = materialy.listaKonspektu(k.getId());
        return KonspektZajecWidok.of(k, mat);
    }

    private void mozeEdytowac(KonspektZajec k) {
        var ja = aktor.wymagaj();
        if (aktor.kadraZalogowana()) {
            return;
        }
        if (ja.getId().equals(k.getAutorId()) && aktor.maRole("ZASTEPOWY")) {
            return;
        }
        throw new HttpException(HttpStatus.FORBIDDEN, "Nie możesz edytować tego konspektu.");
    }

    private KonspektZajec require(Long id) {
        return repo.findById(id).orElseThrow(() ->
                new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono konspektu."));
    }

    private void requireWydarzenie(Long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM wydarzenie WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono wydarzenia.");
        }
    }

    private void requireBlokWWydarzeniu(Long blokId, Long wydarzenieId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM blok_czasowy WHERE id = ? AND wydarzenie_id = ?",
                Integer.class, blokId, wydarzenieId);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Blok nie należy do tego wydarzenia.");
        }
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}