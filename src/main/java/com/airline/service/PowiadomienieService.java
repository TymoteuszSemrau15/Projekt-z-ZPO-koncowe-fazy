package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.Powiadomienie;
import com.airline.repository.PowiadomienieRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PowiadomienieService {

    public record Wynik(int proby, int wydarzenia) {}

    private final PowiadomienieRepository repo;
    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;
    private final UserService userService;

    @Transactional(readOnly = true)
    public List<Powiadomienie> moje() {
        return repo.lista(aktor.wymagaj().getId());
    }

    @Transactional(readOnly = true)
    public int nieprzeczytane() {
        return repo.nieprzeczytane(aktor.wymagaj().getId());
    }

    @Transactional
    public void przeczytane(Long id) {
        if (repo.oznacz(id, aktor.wymagaj().getId()) == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono powiadomienia.");
        }
    }

    @Transactional
    public void przeczytaneWszystkie() {
        repo.oznaczWszystkie(aktor.wymagaj().getId());
    }

    @Transactional
    public int wyslij(Long odbiorcaId, String rola, String tytul, String tresc) {
        aktor.kadra();
        if (tytul == null || tytul.isBlank() || tytul.trim().length() > 200) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Tytuł jest wymagany i może mieć do 200 znaków.");
        }
        if (tresc != null && tresc.length() > 4000) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Treść może mieć do 4000 znaków.");
        }
        String t = tytul.trim();
        if (odbiorcaId != null) {
            istnieje(odbiorcaId);
            repo.wstawWiadomosc(odbiorcaId, t, blank(tresc));
            return 1;
        }
        if (rola == null || rola.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Podaj odbiorcaId albo rolę.");
        }
        String znormalizowana = userService.normalizeRole(rola);
        List<Long> ids = jdbc.query(
                "SELECT id FROM app_user WHERE enabled = TRUE AND role = ?",
                (rs, n) -> rs.getLong("id"), znormalizowana);
        for (Long id : ids) repo.wstawWiadomosc(id, t, blank(tresc));
        return ids.size();
    }

    @Transactional
    public Wynik generujPrzypomnienia() {
        int proby = przypomnijProby();
        int wydarzenia = przypomnijWydarzenia();
        return new Wynik(proby, wydarzenia);
    }

    private int przypomnijProby() {
        record Wiersz(long id, long harcerzId, Long opiekunId, String stopien, int dni) {}
        List<Wiersz> rows = jdbc.query("""
                SELECT p.id, p.harcerz_id, p.opiekun_id, p.stopien,
                       (p.przewidywany_termin_zakonczenia - CURRENT_DATE) AS dni
                  FROM proba_na_stopien p
                  JOIN app_user h ON h.id = p.harcerz_id AND h.enabled = TRUE
                 WHERE p.ukonczona = FALSE
                   AND p.przewidywany_termin_zakonczenia IS NOT NULL
                   AND p.przewidywany_termin_zakonczenia BETWEEN CURRENT_DATE AND CURRENT_DATE + 7
                """, (rs, n) -> new Wiersz(
                rs.getLong("id"),
                rs.getLong("harcerz_id"),
                rs.getObject("opiekun_id", Long.class),
                rs.getString("stopien"),
                rs.getInt("dni")));
        int n = 0;
        for (Wiersz w : rows) {
            String okno = w.dni() <= 1 ? "1" : "7";
            String tytul = w.dni() <= 1 ? "Próba kończy się jutro albo dziś" : "Zbliża się termin próby";
            String tresc = "Próba na stopień " + (w.stopien() == null ? "" : w.stopien())
                    + " — zostało dni: " + w.dni() + ".";
            if (repo.wstawRaz(w.harcerzId(), "PRZYPOMNIENIE_PROBA", tytul, tresc,
                    "PROBA", w.id(), "PROBA:" + w.id() + ":" + okno)) n++;
            if (w.opiekunId() != null && !w.opiekunId().equals(w.harcerzId())) {
                if (repo.wstawRaz(w.opiekunId(), "PRZYPOMNIENIE_PROBA", tytul, tresc,
                        "PROBA", w.id(), "PROBA:" + w.id() + ":" + okno + ":OP")) n++;
            }
        }
        return n;
    }

    private int przypomnijWydarzenia() {
        record Wiersz(long id, long userId, String tytul, String status) {}
        List<Wiersz> rows = jdbc.query("""
                SELECT w.id, u.user_id, w.tytul, u.status_obecnosci
                  FROM wydarzenie w
                  JOIN uczestnictwo_wydarzenie u ON u.wydarzenie_id = w.id
                  JOIN app_user a ON a.id = u.user_id AND a.enabled = TRUE
                 WHERE (
                        u.status_obecnosci = 'POTWIERDZONE'
                        AND w.data_rozpoczecia >= now()
                        AND w.data_rozpoczecia < now() + interval '2 days'
                       )
                    OR (
                        u.status_obecnosci = 'NIEPOTWIERDZONE'
                        AND w.data_rozpoczecia >= now()
                        AND w.data_rozpoczecia < now() + interval '3 days'
                       )
                """, (rs, n) -> new Wiersz(
                rs.getLong("id"), rs.getLong("user_id"),
                rs.getString("tytul"), rs.getString("status_obecnosci")));
        int n = 0;
        for (Wiersz w : rows) {
            boolean niepewny = "NIEPOTWIERDZONE".equals(w.status());
            String tytul = niepewny ? "Potwierdź obecność" : "Zbliża się akcja";
            String tresc = (w.tytul() == null ? "Wydarzenie" : w.tytul())
                    + (niepewny ? " zaczyna się w ciągu 3 dni. Daj znać, czy będziesz."
                    : " zaczyna się w ciągu 2 dni.");
            String klucz = "WYD:" + w.id() + ":" + w.userId() + ":" + (niepewny ? "NIE" : "TAK");
            if (repo.wstawRaz(w.userId(), "PRZYPOMNIENIE_WYDARZENIE", tytul, tresc,
                    "WYDARZENIE", w.id(), klucz)) n++;
        }
        return n;
    }

    private void istnieje(Long userId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM app_user WHERE id = ? AND enabled = TRUE",
                Integer.class, userId);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono aktywnego odbiorcy.");
        }
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}