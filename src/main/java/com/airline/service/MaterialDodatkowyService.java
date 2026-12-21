package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.MaterialDodatkowy;
import com.airline.model.MaterialDodatkowyWidok;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MaterialDodatkowyService {

    private static final Set<String> TYPY = Set.of("MAPA", "KOD_QR", "QUIZ", "INNY");

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;

    private final RowMapper<MaterialDodatkowy> mapper = (rs, n) -> MaterialDodatkowy.builder()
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
            .createdAt(ts(rs.getTimestamp("created_at")))
            .build();

    @Transactional(readOnly = true)
    public List<MaterialDodatkowyWidok> listaBloku(Long blokId) {
        return query("WHERE m.blok_id = ? ORDER BY m.created_at", blokId);
    }

    @Transactional(readOnly = true)
    public List<MaterialDodatkowyWidok> listaKonspektu(Long konspektId) {
        return query("WHERE m.konspekt_id = ? ORDER BY m.created_at", konspektId);
    }

    @Transactional(readOnly = true)
    public MaterialDodatkowyWidok get(Long id) {
        aktor.wymagaj();
        return MaterialDodatkowyWidok.of(require(id));
    }

    @Transactional
    public MaterialDodatkowyWidok utworz(Long blokId, Long konspektId, String typ, String tytul,
                                         String mapaLokalizacja, Integer mapaZoom,
                                         String qrZawartosc, String qrOpis,
                                         String quizJson, String tresc) {
        aktor.kadraLubZastepowy();
        if (blokId == null && konspektId == null) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Materiał musi być podpięty pod blok albo konspekt.");
        }
        if (typ == null || !TYPY.contains(typ)) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Typ materiału: MAPA, KOD_QR, QUIZ albo INNY.");
        }
        if ("MAPA".equals(typ) && (mapaLokalizacja == null || mapaLokalizacja.isBlank())) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Mapa wymaga lokalizacji.");
        }
        if ("KOD_QR".equals(typ) && (qrZawartosc == null || qrZawartosc.isBlank())) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Kod QR wymaga treści do zakodowania.");
        }
        if ("QUIZ".equals(typ) && (quizJson == null || quizJson.isBlank())) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Quiz wymaga JSON z pytaniami.");
        }
        if (blokId != null) {
            istnieje("blok_czasowy", blokId, "Nie znaleziono bloku.");
        }
        if (konspektId != null) {
            istnieje("konspekt_zajec", konspektId, "Nie znaleziono konspektu.");
        }

        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO material_dodatkowy
                        (blok_id, konspekt_id, typ, tytul, mapa_lokalizacja, mapa_zoom,
                         qr_zawartosc, qr_opis, quiz_json, tresc, wygenerowany_przez_id)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            setLong(ps, 1, blokId);
            setLong(ps, 2, konspektId);
            ps.setString(3, typ);
            ps.setString(4, blank(tytul));
            ps.setString(5, blank(mapaLokalizacja));
            if (mapaZoom == null) ps.setNull(6, Types.INTEGER); else ps.setInt(6, mapaZoom);
            ps.setString(7, blank(qrZawartosc));
            ps.setString(8, blank(qrOpis));
            ps.setString(9, blank(quizJson));
            ps.setString(10, blank(tresc));
            ps.setLong(11, aktor.wymagaj().getId());
            return ps;
        }, kh);
        return get(kh.getKey().longValue());
    }

    @Transactional
    public void usun(Long id) {
        aktor.kadraLubZastepowy();
        require(id);
        jdbc.update("DELETE FROM material_dodatkowy WHERE id = ?", id);
    }

    private List<MaterialDodatkowyWidok> query(String where, Long id) {
        return jdbc.query("""
                SELECT m.*, u.username
                  FROM material_dodatkowy m
                  LEFT JOIN app_user u ON u.id = m.wygenerowany_przez_id
                """ + where, mapper, id).stream().map(MaterialDodatkowyWidok::of).toList();
    }

    private MaterialDodatkowy require(Long id) {
        List<MaterialDodatkowy> list = jdbc.query("""
                SELECT m.*, u.username
                  FROM material_dodatkowy m
                  LEFT JOIN app_user u ON u.id = m.wygenerowany_przez_id
                 WHERE m.id = ?
                """, mapper, id);
        if (list.isEmpty()) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono materiału.");
        }
        return list.get(0);
    }

    private void istnieje(String tabela, Long id, String komunikat) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela + " WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, komunikat);
        }
    }

    private static void setLong(PreparedStatement ps, int i, Long v) throws java.sql.SQLException {
        if (v == null) ps.setNull(i, Types.BIGINT); else ps.setLong(i, v);
    }

    private static OffsetDateTime ts(Timestamp t) {
        return t == null ? null : t.toInstant().atOffset(ZoneOffset.UTC);
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v;
    }
}