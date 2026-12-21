package com.airline.repository;

import com.airline.model.DokumentDruzyny;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class DokumentDruzynyRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<DokumentDruzyny> MAPPER = (rs, i) -> DokumentDruzyny.builder()
            .id(rs.getLong("id"))
            .tytul(rs.getString("tytul"))
            .trescHtml(rs.getString("tresc_html"))
            .typ(rs.getString("typ"))
            .utworzonyPrzez(rs.getLong("utworzony_przez"))
            .utworzonyPrzezUsername(rs.getString("username"))
            .createdAt(toOffset(rs.getTimestamp("created_at")))
            .updatedAt(toOffset(rs.getTimestamp("updated_at")))
            .build();

    private static OffsetDateTime toOffset(Timestamp ts) {
        return ts == null ? null : ts.toInstant().atOffset(ZoneOffset.UTC);
    }

    public List<DokumentDruzyny> findAll(String typ, String q) {
        StringBuilder sql = new StringBuilder("""
            SELECT d.*, u.username
            FROM dokument_druzyny d
            JOIN app_user u ON u.id = d.utworzony_przez
            WHERE 1=1
            """);
        if (typ != null && !typ.isBlank()) {
            sql.append(" AND d.typ = ?");
        }
        if (q != null && !q.isBlank()) {
            sql.append(" AND (LOWER(d.tytul) LIKE LOWER(?) OR LOWER(d.tresc_html) LIKE LOWER(?))");
        }
        sql.append(" ORDER BY d.updated_at DESC");

        return jdbc.query(sql.toString(), (ps) -> {
            int idx = 1;
            if (typ != null && !typ.isBlank()) {
                ps.setString(idx++, typ);
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim() + "%";
                ps.setString(idx++, like);
                ps.setString(idx, like);
            }
        }, MAPPER);
    }

    public Optional<DokumentDruzyny> findById(long id) {
        List<DokumentDruzyny> list = jdbc.query("""
            SELECT d.*, u.username
            FROM dokument_druzyny d
            JOIN app_user u ON u.id = d.utworzony_przez
            WHERE d.id = ?
            """, MAPPER, id);
        return list.stream().findFirst();
    }

    public DokumentDruzyny insert(DokumentDruzyny d) {
        KeyHolder key = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                INSERT INTO dokument_druzyny (tytul, tresc_html, typ, utworzony_przez)
                VALUES (?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, d.getTytul());
            ps.setString(2, d.getTrescHtml() != null ? d.getTrescHtml() : "");
            ps.setString(3, d.getTyp());
            ps.setLong(4, d.getUtworzonyPrzez());
            return ps;
        }, key);
        d.setId(((Number) key.getKeys().get("id")).longValue());
        return findById(d.getId()).orElse(d);
    }

    public DokumentDruzyny update(DokumentDruzyny d) {
        jdbc.update("""
            UPDATE dokument_druzyny
            SET tytul = ?, tresc_html = ?, typ = ?, updated_at = now()
            WHERE id = ?
            """, d.getTytul(), d.getTrescHtml(), d.getTyp(), d.getId());
        return findById(d.getId()).orElse(d);
    }

    public boolean delete(long id) {
        return jdbc.update("DELETE FROM dokument_druzyny WHERE id = ?", id) > 0;
    }
}