package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.Sprawnosc;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SprawnoscService {

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;

    public record Przyznanie(Long id, Long userId, String username, String harcerzNazwa,
                             Long sprawnoscId, String nazwa, int liczbaGwiazdek,
                             Long przyznalId, java.time.LocalDate dataPrzyznania) {}

    public record SprawnoscOpcja(Long id, String nazwa, String dzial, int liczbaGwiazdek) {}

    private static final String PRZYZNANIA_SQL = """
            SELECT us.id, us.user_id, u.username,
                   NULLIF(BTRIM(CONCAT_WS(' ', u.imie, u.miano, u.nazwisko)), '') AS harcerz_nazwa,
                   us.sprawnosc_id, s.nazwa, s.liczba_gwiazdek,
                   us.przyznal_id, us.data_przyznania
              FROM uzytkownik_sprawnosc us
              JOIN app_user u ON u.id = us.user_id
              JOIN sprawnosc s ON s.id = us.sprawnosc_id
            """;

    private final RowMapper<Sprawnosc> mapper = (rs, n) -> Sprawnosc.builder()
            .id(rs.getLong("id"))
            .liczbaGwiazdek(rs.getInt("liczba_gwiazdek"))
            .nazwa(rs.getString("nazwa"))
            .dzial(rs.getString("dzial"))
            .wzorDoWyszycia(rs.getString("wzor_do_wyszycia"))
            .zadaniaDoZrealizowania(rs.getString("zadania_do_zrealizowania"))
            .build();

    private final RowMapper<Przyznanie> przyznanieMapper = (rs, n) -> mapPrzyznanie(rs);

    private final RowMapper<SprawnoscOpcja> opcjaMapper = (rs, n) -> new SprawnoscOpcja(
            rs.getLong("id"),
            rs.getString("nazwa"),
            rs.getString("dzial"),
            rs.getInt("liczba_gwiazdek")
    );

    @Transactional(readOnly = true)
    public List<Sprawnosc> lista(String dzial) {
        aktor.wymagaj();
        if (dzial == null || dzial.isBlank()) {
            return jdbc.query("SELECT * FROM sprawnosc ORDER BY dzial NULLS LAST, nazwa", mapper);
        }
        return jdbc.query("SELECT * FROM sprawnosc WHERE dzial = ? ORDER BY nazwa", mapper, dzial.trim());
    }

    @Transactional(readOnly = true)
    public Sprawnosc get(Long id) {
        aktor.wymagaj();
        return require(id);
    }

    @Transactional(readOnly = true)
    public List<Sprawnosc> powiazane(Long id) {
        aktor.wymagaj();
        require(id);
        return jdbc.query("""
                SELECT s.* FROM sprawnosc s
                  JOIN sprawnosc_powiazanie p ON p.powiazana_sprawnosc_id = s.id
                 WHERE p.sprawnosc_id = ?
                 ORDER BY s.nazwa
                """, mapper, id);
    }

    @Transactional(readOnly = true)
    public List<SprawnoscOpcja> wyszukaj(String q) {
        aktor.wymagaj();
        String fraza = "%" + (q == null ? "" : q.trim().toLowerCase(java.util.Locale.ROOT)) + "%";
        return jdbc.query("""
                SELECT id, nazwa, dzial, liczba_gwiazdek
                  FROM sprawnosc
                 WHERE LOWER(nazwa) LIKE ?
                 ORDER BY nazwa
                 LIMIT 20
                """, opcjaMapper, fraza);
    }

    @Transactional
    public Sprawnosc utworz(String nazwa, int liczbaGwiazdek, String dzial,
                            String wzor, String zadania) {
        aktor.kadra();
        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa sprawności jest wymagana.");
        }
        if (liczbaGwiazdek < 0 || liczbaGwiazdek > 5) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Liczba gwiazdek musi być od 0 do 3, albo musi być mistrzowska czy być próbą.");
        }
        var kh = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement("""
                        INSERT INTO sprawnosc (nazwa, liczba_gwiazdek, dzial, wzor_do_wyszycia, zadania_do_zrealizowania)
                        VALUES (?, ?, ?, ?, ?)
                        """, new String[]{"id"});
                ps.setString(1, nazwa.trim());
                ps.setInt(2, liczbaGwiazdek);
                ps.setString(3, blank(dzial));
                ps.setString(4, blank(wzor));
                ps.setString(5, blank(zadania));
                return ps;
            }, kh);
        } catch (DataIntegrityViolationException e) {
            throw new HttpException(HttpStatus.CONFLICT, "Sprawność o tej nazwie już istnieje.");
        }
        return require(kh.getKey().longValue());
    }

    @Transactional
    public Sprawnosc aktualizuj(Long id, String nazwa, int liczbaGwiazdek, String dzial,
                                String wzor, String zadania) {
        aktor.kadra();
        require(id);
        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa sprawności jest wymagana.");
        }
        if (liczbaGwiazdek < 0 || liczbaGwiazdek > 3) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Liczba gwiazdek musi być od 0 do 3.");
        }
        try {
            jdbc.update("""
                    UPDATE sprawnosc
                       SET nazwa = ?, liczba_gwiazdek = ?, dzial = ?, wzor_do_wyszycia = ?, zadania_do_zrealizowania = ?
                     WHERE id = ?
                    """, nazwa.trim(), liczbaGwiazdek, blank(dzial), blank(wzor), blank(zadania), id);
        } catch (DataIntegrityViolationException e) {
            throw new HttpException(HttpStatus.CONFLICT, "Sprawność o tej nazwie już istnieje.");
        }
        return require(id);
    }

    @Transactional
    public void powiaz(Long id, Long innaId) {
        aktor.kadra();
        if (innaId == null) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Podaj sprawność do powiązania.");
        }
        if (id.equals(innaId)) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Sprawność nie może być powiązana sama ze sobą.");
        }
        require(id);
        require(innaId);
        jdbc.update("""
                INSERT INTO sprawnosc_powiazanie (sprawnosc_id, powiazana_sprawnosc_id)
                VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, id, innaId);
    }

    @Transactional
    public void przyznaj(Long userId, Long sprawnoscId) {
        aktor.kadra();
        if (userId == null) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Podaj harcerza.");
        }
        require(sprawnoscId);
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE id = ?", Integer.class, userId);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono harcerza.");
        }
        jdbc.update("""
                INSERT INTO uzytkownik_sprawnosc (user_id, sprawnosc_id, przyznal_id, data_przyznania)
                VALUES (?, ?, ?, CURRENT_DATE)
                ON CONFLICT (user_id, sprawnosc_id) DO NOTHING
                """, userId, sprawnoscId, aktor.wymagaj().getId());
    }

    @Transactional
    public void odbierz(Long userId, Long sprawnoscId) {
        aktor.kadra();
        jdbc.update("DELETE FROM uzytkownik_sprawnosc WHERE user_id = ? AND sprawnosc_id = ?", userId, sprawnoscId);
    }

    @Transactional(readOnly = true)
    public List<Przyznanie> przyznaneHarcerza(Long userId) {
        mozeWidziecPrzyznania(userId);
        return jdbc.query(PRZYZNANIA_SQL + " WHERE us.user_id = ? ORDER BY s.nazwa", przyznanieMapper, userId);
    }

    @Transactional(readOnly = true)
    public List<Przyznanie> ktoMa(Long sprawnoscId) {
        aktor.kadra();
        require(sprawnoscId);
        return jdbc.query(PRZYZNANIA_SQL + " WHERE us.sprawnosc_id = ? ORDER BY u.username", przyznanieMapper, sprawnoscId);
    }

    @Transactional(readOnly = true)
    public List<Statystyka> statystyki() {
        aktor.kadra();
        return jdbc.query("""
                SELECT s.id, s.nazwa, s.dzial, s.liczba_gwiazdek, COUNT(us.id) AS ile
                  FROM sprawnosc s
                  LEFT JOIN uzytkownik_sprawnosc us ON us.sprawnosc_id = s.id
                 GROUP BY s.id
                 ORDER BY ile DESC, s.nazwa
                """, (rs, n) -> new Statystyka(
                rs.getLong("id"), rs.getString("nazwa"), rs.getString("dzial"),
                rs.getInt("liczba_gwiazdek"), rs.getInt("ile")));
    }

    public record Statystyka(Long sprawnoscId, String nazwa, String dzial, int liczbaGwiazdek, int ilePrzyznan) {}

    @Transactional
    public void usun(Long id) {
        aktor.kadra();
        require(id);
        jdbc.update("DELETE FROM sprawnosc WHERE id = ?", id);
    }

    private static Przyznanie mapPrzyznanie(ResultSet rs) throws SQLException {
        return new Przyznanie(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getString("harcerz_nazwa"),
                rs.getLong("sprawnosc_id"),
                rs.getString("nazwa"),
                rs.getInt("liczba_gwiazdek"),
                rs.getObject("przyznal_id", Long.class),
                rs.getDate("data_przyznania") == null ? null : rs.getDate("data_przyznania").toLocalDate()
        );
    }

    private void mozeWidziecPrzyznania(Long userId) {
        var ja = aktor.wymagaj();
        if (!aktor.kadraZalogowana() && !ja.getId().equals(userId)) {
            throw new HttpException(HttpStatus.FORBIDDEN, "Możesz zobaczyć tylko własne sprawności.");
        }
    }

    private Sprawnosc require(Long id) {
        return jdbc.query("SELECT * FROM sprawnosc WHERE id = ?", mapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono sprawności."));
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v;
    }
}