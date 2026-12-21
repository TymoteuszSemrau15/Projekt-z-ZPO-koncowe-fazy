package com.airline.repository;

import com.airline.model.Magazyn;
import com.airline.model.PrzedmiotMagazynowy;
import com.airline.service.MagazynService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MagazynRepository {

    private final JdbcTemplate jdbc;

    private static final String MAGAZYN_SELECT = """
            SELECT m.id,
                   m.kwatermistrz_id,
                   m.nazwa,
                   m.utworzono,
                   u.username AS kwatermistrz_username,
                   u.imie     AS kwatermistrz_imie,
                   u.miano    AS kwatermistrz_miano,
                   u.nazwisko AS kwatermistrz_nazwisko
              FROM magazyn m
              LEFT JOIN app_user u ON u.id = m.kwatermistrz_id
            """;

    private final RowMapper<Magazyn> magazynMapper = (rs, n) -> {
        Timestamp ts = rs.getTimestamp("utworzono");
        String imie = rs.getString("kwatermistrz_imie");
        String miano = rs.getString("kwatermistrz_miano");
        String nazwisko = rs.getString("kwatermistrz_nazwisko");
        String username = rs.getString("kwatermistrz_username");
        return Magazyn.builder()
                .id(rs.getLong("id"))
                .kwatermistrzId(rs.getObject("kwatermistrz_id", Long.class))
                .kwatermistrzUsername(username)
                .kwatermistrzImie(imie)
                .kwatermistrzMiano(miano)
                .kwatermistrzNazwisko(nazwisko)
                .kwatermistrzNazwa(MagazynService.wyswietl(imie, miano, nazwisko, username))
                .nazwa(rs.getString("nazwa"))
                .utworzono(ts != null ? ts.toLocalDateTime() : null)
                .build();
    };

    private final RowMapper<PrzedmiotMagazynowy> przedmiotMapper = (rs, n) -> {
        Timestamp ts = rs.getTimestamp("utworzono");
        return PrzedmiotMagazynowy.builder()
                .id(rs.getLong("id"))
                .magazynId(rs.getObject("magazyn_id", Long.class))
                .nazwa(rs.getString("nazwa"))
                .kategoria(rs.getString("kategoria"))
                .opisMiejsca(rs.getString("opis_miejsca"))
                .szacowanaWartosc(rs.getBigDecimal("szacowana_wartosc"))
                .utworzono(ts != null ? ts.toLocalDateTime() : null)
                .build();
    };

    public List<Magazyn> findAll() {
        return jdbc.query(MAGAZYN_SELECT + " ORDER BY m.id", magazynMapper);
    }

    public Optional<Magazyn> findById(Long id) {
        return jdbc.query(MAGAZYN_SELECT + " WHERE m.id = ?", magazynMapper, id).stream().findFirst();
    }

    public Magazyn insert(String nazwa, Long kwatermistrzId) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO magazyn (nazwa, kwatermistrz_id) VALUES (?,?)", new String[]{"id"});
            ps.setString(1, nazwa);
            if (kwatermistrzId == null) ps.setNull(2, Types.BIGINT);
            else ps.setLong(2, kwatermistrzId);
            return ps;
        }, kh);
        return findById(kh.getKey().longValue()).orElseThrow();
    }

    public int ustawKwatermistrza(Long magazynId, Long userId) {
        return jdbc.update("UPDATE magazyn SET kwatermistrz_id = ? WHERE id = ?", userId, magazynId);
    }

    public int delete(Long magazynId) {
        return jdbc.update("DELETE FROM magazyn WHERE id = ?", magazynId);
    }

    public List<Long> findKlucze(Long magazynId) {
        return jdbc.query("SELECT user_id FROM magazyn_klucz WHERE magazyn_id = ? ORDER BY user_id",
                (rs, n) -> rs.getLong("user_id"), magazynId);
    }

    public int nadajKlucz(Long magazynId, Long userId) {
        return jdbc.update("""
                INSERT INTO magazyn_klucz (magazyn_id, user_id) VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, magazynId, userId);
    }

    public int odbierzKlucz(Long magazynId, Long userId) {
        return jdbc.update("DELETE FROM magazyn_klucz WHERE magazyn_id = ? AND user_id = ?", magazynId, userId);
    }

    public List<PrzedmiotMagazynowy> findPrzedmioty(Long magazynId, String kategoria) {
        if (kategoria == null || kategoria.isBlank()) {
            return jdbc.query("""
                    SELECT * FROM przedmiot_magazynowy
                     WHERE magazyn_id = ?
                     ORDER BY kategoria NULLS LAST, nazwa
                    """, przedmiotMapper, magazynId);
        }
        return jdbc.query("""
                SELECT * FROM przedmiot_magazynowy
                 WHERE magazyn_id = ? AND LOWER(kategoria) = LOWER(?)
                 ORDER BY nazwa
                """, przedmiotMapper, magazynId, kategoria.trim());
    }

    public Optional<PrzedmiotMagazynowy> findPrzedmiot(Long id) {
        return jdbc.query("SELECT * FROM przedmiot_magazynowy WHERE id = ?", przedmiotMapper, id).stream().findFirst();
    }

    public PrzedmiotMagazynowy insertPrzedmiot(Long magazynId, String nazwa, String kategoria,
                                               String opisMiejsca, BigDecimal szacowanaWartosc) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO przedmiot_magazynowy
                        (magazyn_id, nazwa, kategoria, opis_miejsca, szacowana_wartosc)
                    VALUES (?,?,?,?,?)
                    """, new String[]{"id"});
            ps.setLong(1, magazynId);
            ps.setString(2, nazwa);
            ps.setString(3, kategoria);
            ps.setString(4, opisMiejsca);
            if (szacowanaWartosc == null) ps.setNull(5, Types.NUMERIC);
            else ps.setBigDecimal(5, szacowanaWartosc);
            return ps;
        }, kh);
        return findPrzedmiot(kh.getKey().longValue()).orElseThrow();
    }

    public int updatePrzedmiot(Long id, String nazwa, String kategoria, String opisMiejsca,
                               BigDecimal szacowanaWartosc, Long magazynId) {
        return jdbc.update("""
                UPDATE przedmiot_magazynowy
                   SET nazwa = ?, kategoria = ?, opis_miejsca = ?, szacowana_wartosc = ?,
                       magazyn_id = COALESCE(?, magazyn_id)
                 WHERE id = ?
                """, nazwa, kategoria, opisMiejsca, szacowanaWartosc, magazynId, id);
    }

    public int deletePrzedmiot(Long id) {
        return jdbc.update("DELETE FROM przedmiot_magazynowy WHERE id = ?", id);
    }
}