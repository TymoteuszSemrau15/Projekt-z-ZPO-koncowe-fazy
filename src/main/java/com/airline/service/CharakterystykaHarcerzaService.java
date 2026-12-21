package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.CharakterystykaHarcerza;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CharakterystykaHarcerzaService {

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;

    private final RowMapper<CharakterystykaHarcerza> mapper = (rs, n) -> CharakterystykaHarcerza.builder()
            .id(rs.getLong("id"))
            .harcerzId(rs.getLong("harcerz_id"))
            .tresc(rs.getString("tresc"))
            .mocneStrony(rs.getString("mocne_strony"))
            .slabeStrony(rs.getString("slabe_strony"))
            .zalecenia(rs.getString("zalecenia"))
            .utworzonaPrzez(rs.getObject("utworzona_przez", Long.class))
            .utworzonaPrzezUsername(rs.getString("username"))
            .createdAt(ts(rs.getTimestamp("created_at")))
            .updatedAt(ts(rs.getTimestamp("updated_at")))
            .build();

    @Transactional(readOnly = true)
    public Optional<CharakterystykaHarcerza> dlaHarcerza(Long harcerzId) {
        List<CharakterystykaHarcerza> list = jdbc.query(SELECT + " WHERE c.harcerz_id = ?", mapper, harcerzId);
        return list.stream().findFirst();
    }

    @Transactional(readOnly = true)
    public CharakterystykaHarcerza get(Long id) {
        return jdbc.query(SELECT + " WHERE c.id = ?", mapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono charakterystyki."));
    }

    /** Jedna charakterystyka na harcerza (UNIQUE harcerz_id). Zapis ustawia też app_user.charakterystyka_harcerza_id. */
    @Transactional
    public CharakterystykaHarcerza zapisz(Long harcerzId, String tresc, String mocneStrony,
                                          String slabeStrony, String zalecenia) {
        aktor.kadra();
        istniejeUzytkownik(harcerzId);
        Optional<CharakterystykaHarcerza> obecna = dlaHarcerza(harcerzId);
        if (obecna.isPresent()) {
            jdbc.update("""
                    UPDATE charakterystyka_harcerza
                       SET tresc = ?, mocne_strony = ?, slabe_strony = ?, zalecenia = ?, updated_at = now()
                     WHERE id = ?
                    """, blank(tresc), blank(mocneStrony), blank(slabeStrony), blank(zalecenia), obecna.get().getId());
            podlacz(harcerzId, obecna.get().getId());
            return get(obecna.get().getId());
        }
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO charakterystyka_harcerza
                        (harcerz_id, tresc, mocne_strony, slabe_strony, zalecenia, utworzona_przez)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, harcerzId);
            ps.setString(2, blank(tresc));
            ps.setString(3, blank(mocneStrony));
            ps.setString(4, blank(slabeStrony));
            ps.setString(5, blank(zalecenia));
            ps.setLong(6, aktor.wymagaj().getId());
            return ps;
        }, kh);
        long id = kh.getKey().longValue();
        podlacz(harcerzId, id);
        return get(id);
    }

    @Transactional
    public void usun(Long harcerzId) {
        aktor.kadra();
        jdbc.update("UPDATE app_user SET charakterystyka_harcerza_id = NULL, updated_at = now() WHERE id = ?", harcerzId);
        jdbc.update("DELETE FROM charakterystyka_harcerza WHERE harcerz_id = ?", harcerzId);
    }

    private void podlacz(Long harcerzId, Long charakterystykaId) {
        jdbc.update("""
                UPDATE app_user
                   SET charakterystyka_harcerza_id = ?, updated_at = now()
                 WHERE id = ?
                """, charakterystykaId, harcerzId);
    }

    private void istniejeUzytkownik(Long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono harcerza.");
        }
    }

    private static final String SELECT = """
            SELECT c.*, u.username
              FROM charakterystyka_harcerza c
              LEFT JOIN app_user u ON u.id = c.utworzona_przez
            """;

    private static OffsetDateTime ts(Timestamp t) {
        return t == null ? null : t.toInstant().atOffset(ZoneOffset.UTC);
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v;
    }
}