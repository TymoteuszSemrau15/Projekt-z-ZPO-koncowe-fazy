package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.AppUser;
import com.airline.model.ProbaNaStopien;
import com.airline.model.ZadanieNaProbe;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProbaNaStopienService {

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;

    public record ProbaSzczegoly(ProbaNaStopien proba, List<ZadanieNaProbe> zadania) {}

    private final RowMapper<ProbaNaStopien> probaMapper = (rs, n) -> ProbaNaStopien.builder()
            .id(rs.getLong("id"))
            .harcerzId(rs.getLong("harcerz_id"))
            .harcerzUsername(rs.getString("harcerz_username"))
            .opiekunId(rs.getObject("opiekun_id", Long.class))
            .opiekunUsername(rs.getString("opiekun_username"))
            .stopien(rs.getString("stopien"))
            .dataUtworzenia(ldt(rs.getTimestamp("data_utworzenia")))
            .przewidywanyTerminZakonczenia(localDate(rs.getDate("przewidywany_termin_zakonczenia")))
            .uwagiOpiekuna(rs.getString("uwagi_opiekuna"))
            .ukonczona(rs.getBoolean("ukonczona"))
            .dataUkonczenia(localDate(rs.getDate("data_ukonczenia")))
            .build();

    private final RowMapper<ZadanieNaProbe> zadanieMapper = (rs, n) -> ZadanieNaProbe.builder()
            .id(rs.getLong("id"))
            .probaId(rs.getLong("proba_id"))
            .rodzajZadania(rs.getString("rodzaj_zadania"))
            .trescZadania(rs.getString("tresc_zadania"))
            .wyznacznikRealizacji(rs.getString("wyznacznik_realizacji"))
            .przewidywanyTermin(localDate(rs.getDate("przewidywany_termin")))
            .ukonczone(rs.getBoolean("ukonczone"))
            .zgloszoneDoZatwierdzenia(rs.getBoolean("zgloszone_do_zatwierdzenia"))
            .zatwierdzone(rs.getBoolean("zatwierdzone"))
            .build();

    private static final String PROBA_SQL = """
            SELECT p.*, h.username AS harcerz_username, o.username AS opiekun_username
              FROM proba_na_stopien p
              JOIN app_user h ON h.id = p.harcerz_id
              LEFT JOIN app_user o ON o.id = p.opiekun_id
            """;

    @Transactional(readOnly = true)
    public List<ProbaNaStopien> listaHarcerza(Long harcerzId) {
        mozeWidziec(harcerzId, null);
        return jdbc.query(PROBA_SQL + " WHERE p.harcerz_id = ? ORDER BY p.data_utworzenia DESC",
                probaMapper, harcerzId);
    }

    @Transactional(readOnly = true)
    public ProbaSzczegoly get(Long id) {
        ProbaNaStopien p = requireProba(id);
        mozeWidziec(p.getHarcerzId(), p.getOpiekunId());
        return new ProbaSzczegoly(p, zadania(id));
    }

    @Transactional
    public ProbaNaStopien utworz(Long harcerzId, Long opiekunId, String stopien, LocalDate przewidywanyKoniec) {
        aktor.kadra();
        if (stopien == null || stopien.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Stopień próby jest wymagany.");
        }
        istniejeUser(harcerzId, "Nie znaleziono harcerza.");
        if (opiekunId != null) {
            istniejeUser(opiekunId, "Nie znaleziono opiekuna próby.");
        }
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO proba_na_stopien (harcerz_id, opiekun_id, stopien, przewidywany_termin_zakonczenia)
                    VALUES (?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, harcerzId);
            if (opiekunId == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, opiekunId);
            ps.setString(3, stopien.trim());
            if (przewidywanyKoniec == null) ps.setNull(4, Types.DATE); else ps.setDate(4, Date.valueOf(przewidywanyKoniec));
            return ps;
        }, kh);
        return requireProba(kh.getKey().longValue());
    }

    @Transactional
    public ProbaNaStopien uwagi(Long id, String uwagi, LocalDate przewidywanyKoniec) {
        ProbaNaStopien p = requireProba(id);
        mozeProwadzic(p);
        jdbc.update("""
                UPDATE proba_na_stopien
                   SET uwagi_opiekuna = ?,
                       przewidywany_termin_zakonczenia = COALESCE(CAST(? AS date), przewidywany_termin_zakonczenia)
                 WHERE id = ?
                """, blank(uwagi), przewidywanyKoniec == null ? null : Date.valueOf(przewidywanyKoniec), id);
        return requireProba(id);
    }

    @Transactional
    public ProbaNaStopien zakoncz(Long id, boolean ukonczona) {
        ProbaNaStopien p = requireProba(id);
        mozeProwadzic(p);
        if (ukonczona) {
            jdbc.update("""
                    UPDATE proba_na_stopien
                       SET ukonczona = TRUE, data_ukonczenia = CURRENT_DATE
                     WHERE id = ?
                    """, id);
        } else {
            jdbc.update("""
                    UPDATE proba_na_stopien
                       SET ukonczona = FALSE, data_ukonczenia = NULL
                     WHERE id = ?
                    """, id);
        }
        return requireProba(id);
    }

    @Transactional
    public ZadanieNaProbe dodajZadanie(Long probaId, String rodzaj, String tresc,
                                       String wyznacznik, LocalDate termin) {
        ProbaNaStopien p = requireProba(probaId);
        mozeProwadzic(p);
        if (tresc == null || tresc.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Treść zadania jest wymagana.");
        }
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO zadanie_na_probe
                        (proba_id, rodzaj_zadania, tresc_zadania, wyznacznik_realizacji, przewidywany_termin)
                    VALUES (?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, probaId);
            ps.setString(2, blank(rodzaj));
            ps.setString(3, tresc.trim());
            ps.setString(4, blank(wyznacznik));
            if (termin == null) ps.setNull(5, Types.DATE); else ps.setDate(5, Date.valueOf(termin));
            return ps;
        }, kh);
        return requireZadanie(kh.getKey().longValue());
    }

    @Transactional
    public ZadanieNaProbe zglosDoZatwierdzenia(Long zadanieId) {
        ZadanieNaProbe z = requireZadanie(zadanieId);
        ProbaNaStopien p = requireProba(z.getProbaId());
        AppUser ja = aktor.wymagaj();
        boolean wlasna = ja.getId().equals(p.getHarcerzId());
        if (!wlasna && !prowadzi(p, ja)) {
            throw new HttpException(HttpStatus.FORBIDDEN, "To nie Twoja próba.");
        }
        jdbc.update("""
                UPDATE zadanie_na_probe
                   SET zgloszone_do_zatwierdzenia = TRUE
                 WHERE id = ?
                """, zadanieId);
        return requireZadanie(zadanieId);
    }

    @Transactional
    public ZadanieNaProbe zatwierdzZadanie(Long zadanieId, boolean zatwierdzone) {
        ZadanieNaProbe z = requireZadanie(zadanieId);
        mozeProwadzic(requireProba(z.getProbaId()));
        jdbc.update("""
                UPDATE zadanie_na_probe
                   SET zatwierdzone = ?, ukonczone = ?, zgloszone_do_zatwierdzenia = FALSE
                 WHERE id = ?
                """, zatwierdzone, zatwierdzone, zadanieId);
        return requireZadanie(zadanieId);
    }

    @Transactional
    public void przypiszOsoby(Long zadanieId, List<Long> userIds) {
        ZadanieNaProbe z = requireZadanie(zadanieId);
        mozeProwadzic(requireProba(z.getProbaId()));
        jdbc.update("DELETE FROM zadanie_probe_osoba WHERE zadanie_id = ?", zadanieId);
        if (userIds == null) return;
        for (Long userId : userIds) {
            istniejeUser(userId, "Nie znaleziono osoby powiązanej z zadaniem.");
            jdbc.update("INSERT INTO zadanie_probe_osoba (zadanie_id, user_id) VALUES (?, ?)", zadanieId, userId);
        }
    }

    @Transactional(readOnly = true)
    public List<Long> osobyZadania(Long zadanieId) {
        requireZadanie(zadanieId);
        return jdbc.query("SELECT user_id FROM zadanie_probe_osoba WHERE zadanie_id = ?",
                (rs, n) -> rs.getLong(1), zadanieId);
    }

    @Transactional
    public void usunZadanie(Long zadanieId) {
        ZadanieNaProbe z = requireZadanie(zadanieId);
        mozeProwadzic(requireProba(z.getProbaId()));
        jdbc.update("DELETE FROM zadanie_na_probe WHERE id = ?", zadanieId);
    }

    private List<ZadanieNaProbe> zadania(Long probaId) {
        return jdbc.query("SELECT * FROM zadanie_na_probe WHERE proba_id = ? ORDER BY id", zadanieMapper, probaId);
    }

    private void mozeWidziec(Long harcerzId, Long opiekunId) {
        AppUser ja = aktor.wymagaj();
        if (aktor.kadraZalogowana() || ja.getId().equals(harcerzId) || ja.getId().equals(opiekunId)) {
            return;
        }
        throw new HttpException(HttpStatus.FORBIDDEN, "Brak wglądu w tę próbę.");
    }

    private void mozeProwadzic(ProbaNaStopien p) {
        if (!prowadzi(p, aktor.wymagaj())) {
            throw new HttpException(HttpStatus.FORBIDDEN, "Próbę prowadzi opiekun albo kadra.");
        }
    }

    private boolean prowadzi(ProbaNaStopien p, AppUser ja) {
        return aktor.kadraZalogowana() || ja.getId().equals(p.getOpiekunId());
    }

    private ProbaNaStopien requireProba(Long id) {
        return jdbc.query(PROBA_SQL + " WHERE p.id = ?", probaMapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono próby."));
    }

    private ZadanieNaProbe requireZadanie(Long id) {
        return jdbc.query("SELECT * FROM zadanie_na_probe WHERE id = ?", zadanieMapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono zadania próby."));
    }

    private void istniejeUser(Long id, String komunikat) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) throw new HttpException(HttpStatus.NOT_FOUND, komunikat);
    }

    private static LocalDateTime ldt(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }

    private static LocalDate localDate(Date d) {
        return d == null ? null : d.toLocalDate();
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}