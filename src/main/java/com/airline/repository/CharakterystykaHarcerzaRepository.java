package com.airline.repository;

import com.airline.model.CharakterystykaHarcerza;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class CharakterystykaHarcerzaRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<CharakterystykaHarcerza> mapper = (rs, n) -> {
        Timestamp c = rs.getTimestamp("created_at");
        Timestamp u = rs.getTimestamp("updated_at");
        return CharakterystykaHarcerza.builder()
                .id(rs.getLong("id"))
                .harcerzId(rs.getLong("harcerz_id"))
                .tresc(rs.getString("tresc"))
                .mocneStrony(rs.getString("mocne_strony"))
                .slabeStrony(rs.getString("slabe_strony"))
                .zalecenia(rs.getString("zalecenia"))
                .utworzonaPrzez(rs.getObject("utworzona_przez", Long.class))
                .utworzonaPrzezUsername(rs.getString("autor_username"))
                .createdAt(c != null ? c.toInstant().atOffset(ZoneOffset.UTC) : null)
                .updatedAt(u != null ? u.toInstant().atOffset(ZoneOffset.UTC) : null)
                .build();
    };

    private static final String SELECT = """
            SELECT c.*, u.username AS autor_username
              FROM charakterystyka_harcerza c
              LEFT JOIN app_user u ON u.id = c.utworzona_przez
            """;

    public Optional<CharakterystykaHarcerza> findByHarcerz(Long harcerzId) {
        return jdbc.query(SELECT + " WHERE c.harcerz_id = ?", mapper, harcerzId).stream().findFirst();
    }

    public CharakterystykaHarcerza upsert(Long harcerzId, String tresc, String mocne, String slabe,
                                          String zalecenia, Long autorId) {
        Optional<CharakterystykaHarcerza> existing = findByHarcerz(harcerzId);
        if (existing.isPresent()) {
            jdbc.update("""
                    UPDATE charakterystyka_harcerza
                       SET tresc = ?, mocne_strony = ?, slabe_strony = ?, zalecenia = ?, updated_at = now()
                     WHERE harcerz_id = ?
                    """, tresc, mocne, slabe, zalecenia, harcerzId);
            return findByHarcerz(harcerzId).orElseThrow();
        }
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO charakterystyka_harcerza
                        (harcerz_id, tresc, mocne_strony, slabe_strony, zalecenia, utworzona_przez)
                    VALUES (?,?,?,?,?,?)
                    """, new String[]{"id"});
            ps.setLong(1, harcerzId);
            ps.setString(2, tresc);
            ps.setString(3, mocne);
            ps.setString(4, slabe);
            ps.setString(5, zalecenia);
            if (autorId == null) ps.setNull(6, Types.BIGINT); else ps.setLong(6, autorId);
            return ps;
        }, kh);
        long id = kh.getKey().longValue();
        jdbc.update("UPDATE app_user SET charakterystyka_harcerza_id = ? WHERE id = ?", id, harcerzId);
        return findByHarcerz(harcerzId).orElseThrow();
    }

    public int deleteByHarcerz(Long harcerzId) {
        jdbc.update("UPDATE app_user SET charakterystyka_harcerza_id = NULL WHERE id = ?", harcerzId);
        return jdbc.update("DELETE FROM charakterystyka_harcerza WHERE harcerz_id = ?", harcerzId);
    }
}