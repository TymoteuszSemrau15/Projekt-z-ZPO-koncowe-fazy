
package com.airline.repository;

import com.airline.model.KonspektZajec;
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
public class KonspektZajecRepository {

    private final JdbcTemplate jdbcTemplate;

    private static OffsetDateTime ts(Timestamp t) {
        return t == null ? null : t.toInstant().atOffset(ZoneOffset.UTC);
    }

    private static final String SELECT = """
            SELECT k.*, u.username AS autor_username
              FROM konspekt_zajec k
              JOIN app_user u ON u.id = k.autor_id
            """;

    private final RowMapper<KonspektZajec> mapper = (rs, n) -> KonspektZajec.builder()
            .id(rs.getLong("id"))
            .blokId(rs.getObject("blok_id", Long.class))
            .wydarzenieId(rs.getLong("wydarzenie_id"))
            .autorId(rs.getLong("autor_id"))
            .autorUsername(rs.getString("autor_username"))
            .tytul(rs.getString("tytul"))
            .celZajec(rs.getString("cel_zajec"))
            .przebieg(rs.getString("przebieg"))
            .materialyTekst(rs.getString("materialy_tekst"))
            .status(rs.getString("status"))
            .uwagiWeryfikatora(rs.getString("uwagi_weryfikatora"))
            .createdAt(ts(rs.getTimestamp("created_at")))
            .updatedAt(ts(rs.getTimestamp("updated_at")))
            .build();

    public List<KonspektZajec> findByWydarzenieId(Long wydarzenieId) {
        return jdbcTemplate.query(
                SELECT + " WHERE k.wydarzenie_id = ? ORDER BY k.created_at",
                mapper, wydarzenieId);
    }

    public List<KonspektZajec> findByBlokId(Long blokId) {
        return jdbcTemplate.query(
                SELECT + " WHERE k.blok_id = ? ORDER BY k.created_at",
                mapper, blokId);
    }

    /** Konspekty powiązane z wydarzeniem, ale BEZ bloku (bezpośrednio z wydarzeniem) */
    public List<KonspektZajec> findByWydarzenieIdWithoutBlok(Long wydarzenieId) {
        return jdbcTemplate.query(
                SELECT + " WHERE k.wydarzenie_id = ? AND k.blok_id IS NULL ORDER BY k.created_at",
                mapper, wydarzenieId);
    }

    /** Konspekty oczekujące na zatwierdzenie (UC 06) */
    public List<KonspektZajec> findOczekujace(Long wydarzenieId) {
        return jdbcTemplate.query(
                SELECT + " WHERE k.wydarzenie_id = ? AND k.status = 'OCZEKUJACY' ORDER BY k.created_at",
                mapper, wydarzenieId);
    }

    public Optional<KonspektZajec> findById(Long id) {
        return jdbcTemplate.query(SELECT + " WHERE k.id = ?", mapper, id)
                .stream().findFirst();
    }

    public Long insert(KonspektZajec k) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbcTemplate.update(conn -> {
            PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO konspekt_zajec
                        (blok_id, wydarzenie_id, autor_id, tytul, cel_zajec, przebieg, materialy_tekst)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            if (k.getBlokId() == null) ps.setNull(1, Types.BIGINT); else ps.setLong(1, k.getBlokId());
            ps.setLong(2, k.getWydarzenieId());
            ps.setLong(3, k.getAutorId());
            ps.setString(4, k.getTytul());
            setNullable(ps, 5, k.getCelZajec());
            setNullable(ps, 6, k.getPrzebieg());
            setNullable(ps, 7, k.getMaterialyTekst());
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    public void update(KonspektZajec k) {
        jdbcTemplate.update("""
                UPDATE konspekt_zajec
                   SET tytul = ?, cel_zajec = ?, przebieg = ?, materialy_tekst = ?, updated_at = now()
                 WHERE id = ?
                """,
                k.getTytul(), k.getCelZajec(), k.getPrzebieg(), k.getMaterialyTekst(), k.getId());
    }

    /** Zatwierdzenie lub odesłanie do poprawy (UC 06) */
    public void zatwierdz(Long id, String status, String uwagi) {
        jdbcTemplate.update("""
                UPDATE konspekt_zajec
                   SET status = ?, uwagi_weryfikatora = ?, updated_at = now()
                 WHERE id = ?
                """, status, uwagi, id);
    }

    public void delete(Long id) {
        jdbcTemplate.update("DELETE FROM konspekt_zajec WHERE id = ?", id);
    }

    private static void setNullable(PreparedStatement ps, int idx, String val)
            throws java.sql.SQLException {
        if (val == null) ps.setNull(idx, Types.VARCHAR); else ps.setString(idx, val);
    }
}
