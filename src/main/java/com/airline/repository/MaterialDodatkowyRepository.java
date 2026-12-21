package com.airline.repository;

import com.airline.model.MaterialDodatkowy;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MaterialDodatkowyRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<MaterialDodatkowy> mapper = (rs, n) -> {
        Timestamp c = rs.getTimestamp("created_at");
        return MaterialDodatkowy.builder()
                .id(rs.getLong("id"))
                .blokId(rs.getObject("blok_id", Long.class))
                .konspektId(rs.getObject("konspekt_id", Long.class))
                .typ(rs.getString("typ"))
                .tytul(rs.getString("tytul"))
                .mapaLokalizacja(rs.getString("mapa_lokalizacja"))
                .mapaZoom(rs.getObject("mapa_zoom", Integer.class))
                .qrZawartosc(rs.getString("qr_zawartosc"))
                .qrOpis(rs.getString("qr_opis"))
                .quizJson(rs.getString("quiz_json"))
                .tresc(rs.getString("tresc"))
                .wygenerowanyPrzezId(rs.getObject("wygenerowany_przez_id", Long.class))
                .wygenerowanyPrzezUsername(rs.getString("username"))
                .createdAt(c != null ? c.toInstant().atOffset(ZoneOffset.UTC) : null)
                .build();
    };

    private static final String SELECT = """
            SELECT m.*, u.username
              FROM material_dodatkowy m
              LEFT JOIN app_user u ON u.id = m.wygenerowany_przez_id
            """;

    public List<MaterialDodatkowy> findByBlok(Long blokId) {
        return jdbc.query(SELECT + " WHERE m.blok_id = ? ORDER BY m.created_at", mapper, blokId);
    }

    public List<MaterialDodatkowy> findByKonspekt(Long konspektId) {
        return jdbc.query(SELECT + " WHERE m.konspekt_id = ? ORDER BY m.created_at", mapper, konspektId);
    }

    public Optional<MaterialDodatkowy> findById(Long id) {
        return jdbc.query(SELECT + " WHERE m.id = ?", mapper, id).stream().findFirst();
    }

    public MaterialDodatkowy insert(Long blokId, Long konspektId, String typ, String tytul,
                                    String mapaLokalizacja, Integer mapaZoom,
                                    String qrZawartosc, String qrOpis, String quizJson, String tresc,
                                    Long autorId) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO material_dodatkowy
                        (blok_id, konspekt_id, typ, tytul, mapa_lokalizacja, mapa_zoom,
                         qr_zawartosc, qr_opis, quiz_json, tresc, wygenerowany_przez_id)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?)
                    """, new String[]{"id"});
            if (blokId == null) ps.setNull(1, Types.BIGINT); else ps.setLong(1, blokId);
            if (konspektId == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, konspektId);
            ps.setString(3, typ);
            ps.setString(4, tytul);
            ps.setString(5, mapaLokalizacja);
            if (mapaZoom == null) ps.setNull(6, Types.INTEGER); else ps.setInt(6, mapaZoom);
            ps.setString(7, qrZawartosc);
            ps.setString(8, qrOpis);
            ps.setString(9, quizJson);
            ps.setString(10, tresc);
            if (autorId == null) ps.setNull(11, Types.BIGINT); else ps.setLong(11, autorId);
            return ps;
        }, kh);
        return findById(kh.getKey().longValue()).orElseThrow();
    }

    public int delete(Long id) {
        return jdbc.update("DELETE FROM material_dodatkowy WHERE id = ?", id);
    }
}