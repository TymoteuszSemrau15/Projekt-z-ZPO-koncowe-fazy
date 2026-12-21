package com.airline.repository;

import com.airline.model.ProbaNaStopien;
import com.airline.model.ZadanieNaProbe;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ProbaNaStopienRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<ProbaNaStopien> probaMapper = (rs, n) -> {
        Timestamp ts = rs.getTimestamp("data_utworzenia");
        Date koniec = rs.getDate("przewidywany_termin_zakonczenia");
        Date ukon = rs.getDate("data_ukonczenia");
        return ProbaNaStopien.builder()
                .id(rs.getLong("id"))
                .harcerzId(rs.getLong("harcerz_id"))
                .harcerzUsername(rs.getString("harcerz_username"))
                .opiekunId(rs.getObject("opiekun_id", Long.class))
                .opiekunUsername(rs.getString("opiekun_username"))
                .stopien(rs.getString("stopien"))
                .dataUtworzenia(ts != null ? ts.toLocalDateTime() : null)
                .przewidywanyTerminZakonczenia(koniec != null ? koniec.toLocalDate() : null)
                .uwagiOpiekuna(rs.getString("uwagi_opiekuna"))
                .ukonczona(rs.getBoolean("ukonczona"))
                .dataUkonczenia(ukon != null ? ukon.toLocalDate() : null)
                .build();
    };

    private final RowMapper<ZadanieNaProbe> zadanieMapper = (rs, n) -> {
        Date termin = rs.getDate("przewidywany_termin");
        return ZadanieNaProbe.builder()
                .id(rs.getLong("id"))
                .probaId(rs.getLong("proba_id"))
                .rodzajZadania(rs.getString("rodzaj_zadania"))
                .trescZadania(rs.getString("tresc_zadania"))
                .wyznacznikRealizacji(rs.getString("wyznacznik_realizacji"))
                .przewidywanyTermin(termin != null ? termin.toLocalDate() : null)
                .ukonczone(rs.getBoolean("ukonczone"))
                .zgloszoneDoZatwierdzenia(rs.getBoolean("zgloszone_do_zatwierdzenia"))
                .zatwierdzone(rs.getBoolean("zatwierdzone"))
                .build();
    };

    private static final String PROBA_SELECT = """
            SELECT p.*, h.username AS harcerz_username, o.username AS opiekun_username
              FROM proba_na_stopien p
              JOIN app_user h ON h.id = p.harcerz_id
              LEFT JOIN app_user o ON o.id = p.opiekun_id
            """;

    public List<ProbaNaStopien> findByHarcerz(Long harcerzId) {
        return jdbc.query(PROBA_SELECT + " WHERE p.harcerz_id = ? ORDER BY p.data_utworzenia DESC",
                probaMapper, harcerzId);
    }

    public Optional<ProbaNaStopien> findById(Long id) {
        return jdbc.query(PROBA_SELECT + " WHERE p.id = ?", probaMapper, id).stream().findFirst();
    }

    public ProbaNaStopien insert(Long harcerzId, Long opiekunId, String stopien, LocalDate przewidywanyKoniec) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO proba_na_stopien (harcerz_id, opiekun_id, stopien, przewidywany_termin_zakonczenia)
                    VALUES (?,?,?,?)
                    """, new String[]{"id"});
            ps.setLong(1, harcerzId);
            if (opiekunId == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, opiekunId);
            ps.setString(3, stopien);
            if (przewidywanyKoniec == null) ps.setNull(4, Types.DATE); else ps.setDate(4, Date.valueOf(przewidywanyKoniec));
            return ps;
        }, kh);
        return findById(kh.getKey().longValue()).orElseThrow();
    }

    public int updateUwagi(Long id, String uwagi, LocalDate przewidywanyKoniec) {
        return jdbc.update("""
                UPDATE proba_na_stopien
                   SET uwagi_opiekuna = ?, przewidywany_termin_zakonczenia = ?
                 WHERE id = ?
                """, uwagi, przewidywanyKoniec == null ? null : Date.valueOf(przewidywanyKoniec), id);
    }

    public int zakoncz(Long id, boolean ukonczona) {
        return jdbc.update("""
                UPDATE proba_na_stopien
                   SET ukonczona = ?, data_ukonczenia = CASE WHEN ? THEN CURRENT_DATE ELSE NULL END
                 WHERE id = ?
                """, ukonczona, ukonczona, id);
    }

    public List<ZadanieNaProbe> findZadania(Long probaId) {
        return jdbc.query("SELECT * FROM zadanie_na_probe WHERE proba_id = ? ORDER BY id", zadanieMapper, probaId);
    }

    public Optional<ZadanieNaProbe> findZadanie(Long id) {
        return jdbc.query("SELECT * FROM zadanie_na_probe WHERE id = ?", zadanieMapper, id).stream().findFirst();
    }

    public ZadanieNaProbe insertZadanie(Long probaId, String rodzaj, String tresc, String wyznacznik, LocalDate termin) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO zadanie_na_probe
                        (proba_id, rodzaj_zadania, tresc_zadania, wyznacznik_realizacji, przewidywany_termin)
                    VALUES (?,?,?,?,?)
                    """, new String[]{"id"});
            ps.setLong(1, probaId);
            ps.setString(2, rodzaj);
            ps.setString(3, tresc);
            ps.setString(4, wyznacznik);
            if (termin == null) ps.setNull(5, Types.DATE); else ps.setDate(5, Date.valueOf(termin));
            return ps;
        }, kh);
        return findZadanie(kh.getKey().longValue()).orElseThrow();
    }

    public int zglosZadanie(Long zadanieId) {
        return jdbc.update("""
                UPDATE zadanie_na_probe
                   SET zgloszone_do_zatwierdzenia = TRUE, ukonczone = TRUE
                 WHERE id = ?
                """, zadanieId);
    }

    public int zatwierdzZadanie(Long zadanieId, boolean zatwierdzone) {
        return jdbc.update("UPDATE zadanie_na_probe SET zatwierdzone = ? WHERE id = ?", zatwierdzone, zadanieId);
    }

    public int deleteZadanie(Long zadanieId) {
        return jdbc.update("DELETE FROM zadanie_na_probe WHERE id = ?", zadanieId);
    }

    public void replaceOsoby(Long zadanieId, List<Long> userIds) {
        jdbc.update("DELETE FROM zadanie_probe_osoba WHERE zadanie_id = ?", zadanieId);
        if (userIds == null) return;
        for (Long userId : userIds) {
            jdbc.update("INSERT INTO zadanie_probe_osoba (zadanie_id, user_id) VALUES (?, ?)", zadanieId, userId);
        }
    }

    public List<Long> findOsoby(Long zadanieId) {
        return jdbc.query("SELECT user_id FROM zadanie_probe_osoba WHERE zadanie_id = ? ORDER BY user_id",
                (rs, n) -> rs.getLong("user_id"), zadanieId);
    }
}