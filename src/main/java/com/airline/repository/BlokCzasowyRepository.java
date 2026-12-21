package com.airline.repository;

import com.airline.model.BlokCzasowy;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class BlokCzasowyRepository {

    private final JdbcTemplate jdbcTemplate;

    private static OffsetDateTime ts(Timestamp t) {
        return t == null ? null : t.toInstant().atOffset(ZoneOffset.UTC);
    }

    private static final String SELECT = """
            SELECT b.*,
                   u.username AS odpowiedzialny_username
              FROM blok_czasowy b
              LEFT JOIN app_user u ON u.id = b.odpowiedzialny_id
            """;

    private final RowMapper<BlokCzasowy> mapper = (rs, n) -> BlokCzasowy.builder()
            .id(rs.getLong("id"))
            .wydarzenieId(rs.getLong("wydarzenie_id"))
            .nazwaBlobku(rs.getString("nazwa_bloku"))
            .opis(rs.getString("opis"))
            .szczegoly(rs.getString("szczegoly"))
            .priorytet(rs.getString("priorytet"))
            .status(rs.getString("status"))
            .kolejnosc(rs.getObject("kolejnosc") == null ? 0 : rs.getInt("kolejnosc"))
            .odpowiedzialnyId(rs.getObject("odpowiedzialny_id", Long.class))
            .odpowiedzialnyUsername(rs.getString("odpowiedzialny_username"))
            .terminOddania(ts(rs.getTimestamp("termin_oddania")))
            .czasStart(ts(rs.getTimestamp("czas_start")))
            .czasKoniec(ts(rs.getTimestamp("czas_koniec")))
            .build();

    public List<BlokCzasowy> findByWydarzenieId(Long wydarzenieId) {
        return jdbcTemplate.query(
                SELECT + """
                         WHERE b.wydarzenie_id = ?
                         ORDER BY b.kolejnosc, b.id
                        """,
                mapper, wydarzenieId);
    }

    public Optional<BlokCzasowy> findById(Long id) {
        return jdbcTemplate.query(SELECT + " WHERE b.id = ?", mapper, id)
                .stream().findFirst();
    }

    public int nextKolejnosc(Long wydarzenieId, String status) {
        Integer n = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(kolejnosc), -1) + 1 FROM blok_czasowy WHERE wydarzenie_id = ? AND status = ?",
                Integer.class, wydarzenieId, status);
        return n == null ? 0 : n;
    }

    public Long insert(BlokCzasowy b) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbcTemplate.update(conn -> {
            PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO blok_czasowy
                        (wydarzenie_id, nazwa_bloku, opis, szczegoly, priorytet,
                         odpowiedzialny_id, termin_oddania, czas_start, czas_koniec,
                         status, kolejnosc)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, b.getWydarzenieId());
            ps.setString(2, b.getNazwaBlobku());
            setNullable(ps, 3, b.getOpis(), Types.VARCHAR);
            setNullable(ps, 4, b.getSzczegoly(), Types.VARCHAR);
            ps.setString(5, b.getPriorytet() == null ? "NORMALNY" : b.getPriorytet());
            setNullableLong(ps, 6, b.getOdpowiedzialnyId());
            setNullableTs(ps, 7, b.getTerminOddania());
            setNullableTs(ps, 8, b.getCzasStart());
            setNullableTs(ps, 9, b.getCzasKoniec());
            ps.setString(10, b.getStatus() == null ? "DO_ZROBIENIA" : b.getStatus());
            ps.setInt(11, b.getKolejnosc() == null ? 0 : b.getKolejnosc());
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    public void update(BlokCzasowy b) {
        jdbcTemplate.update("""
                UPDATE blok_czasowy
                   SET nazwa_bloku = ?, opis = ?, szczegoly = ?, priorytet = ?,
                       odpowiedzialny_id = ?, termin_oddania = ?, czas_start = ?, czas_koniec = ?,
                       status = ?, kolejnosc = ?
                 WHERE id = ?
                """,
                b.getNazwaBlobku(), b.getOpis(), b.getSzczegoly(), b.getPriorytet(),
                b.getOdpowiedzialnyId(),
                b.getTerminOddania() == null ? null : Timestamp.from(b.getTerminOddania().toInstant()),
                b.getCzasStart() == null ? null : Timestamp.from(b.getCzasStart().toInstant()),
                b.getCzasKoniec() == null ? null : Timestamp.from(b.getCzasKoniec().toInstant()),
                b.getStatus() == null ? "DO_ZROBIENIA" : b.getStatus(),
                b.getKolejnosc() == null ? 0 : b.getKolejnosc(),
                b.getId());
    }

    public void updateStatus(Long id, String status, int kolejnosc) {
        jdbcTemplate.update(
                "UPDATE blok_czasowy SET status = ?, kolejnosc = ? WHERE id = ?",
                status, kolejnosc, id);
    }

    public void delete(Long id) {
        jdbcTemplate.update("DELETE FROM blok_czasowy WHERE id = ?", id);
    }

    public boolean existsByWydarzenie(Long id, Long wydarzenieId) {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM blok_czasowy WHERE id = ? AND wydarzenie_id = ?",
                Integer.class, id, wydarzenieId);
        return cnt != null && cnt > 0;
    }

    private static void setNullable(PreparedStatement ps, int idx, String val, int sqlType)
            throws java.sql.SQLException {
        if (val == null) ps.setNull(idx, sqlType);
        else ps.setString(idx, val);
    }

    private static void setNullableLong(PreparedStatement ps, int idx, Long val)
            throws java.sql.SQLException {
        if (val == null) ps.setNull(idx, Types.BIGINT);
        else ps.setLong(idx, val);
    }

    private static void setNullableTs(PreparedStatement ps, int idx, OffsetDateTime val)
            throws java.sql.SQLException {
        if (val == null) ps.setNull(idx, Types.TIMESTAMP_WITH_TIMEZONE);
        else ps.setTimestamp(idx, Timestamp.from(val.toInstant()));
    }
}