package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.PomyslZKoszyka;
import com.airline.model.Sprawnosc;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PomyslZKoszykaService {

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;

    private final RowMapper<PomyslZKoszyka> mapper = (rs, n) -> PomyslZKoszyka.builder()
            .id(rs.getLong("id"))
            .priorytet(rs.getInt("priorytet"))
            .dziedzina(rs.getString("dziedzina"))
            .dzial(rs.getString("dzial"))
            .autorId(rs.getObject("autor_id", Long.class))
            .autorUsername(rs.getString("username"))
            .temat(rs.getString("temat"))
            .tresc(rs.getString("tresc"))
            .przewidywanyCzas(rs.getObject("przewidywany_czas", Integer.class))
            .zalecanyOkres(rs.getString("zalecany_okres"))
            .utworzono(ldt(rs.getTimestamp("utworzono")))
            .build();

    private static final String SELECT = """
            SELECT p.*, u.username
              FROM pomysl_z_koszyka p
              LEFT JOIN app_user u ON u.id = p.autor_id
            """;

    @Transactional(readOnly = true)
    public List<PomyslZKoszyka> lista(String dziedzina, String q) {
        aktor.kadraLubZastepowy();
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (dziedzina != null && !dziedzina.isBlank()) {
            sql.append(" AND p.dziedzina = ?");
            args.add(dziedzina.trim());
        }
        if (q != null && !q.isBlank()) {
            sql.append(" AND (LOWER(p.temat) LIKE ? OR LOWER(COALESCE(p.tresc,'')) LIKE ?)");
            String like = "%" + q.trim().toLowerCase() + "%";
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY p.priorytet DESC, LOWER(p.temat)");
        List<PomyslZKoszyka> wynik = jdbc.query(sql.toString(), mapper, args.toArray());
        if (wynik.isEmpty()) {
            return wynik;
        }

        Map<Long, List<Long>> mapa = new HashMap<>();
        jdbc.query("SELECT pomysl_id, zastep_id FROM pomysl_zastep", rs -> {
            mapa.computeIfAbsent(rs.getLong("pomysl_id"), k -> new ArrayList<>())
                    .add(rs.getLong("zastep_id"));
        });
        for (PomyslZKoszyka p : wynik) {
            p.setZrealizowaneZastepy(mapa.getOrDefault(p.getId(), List.of()));
        }
        return wynik;
    }

    @Transactional(readOnly = true)
    public PomyslZKoszyka get(Long id) {
        aktor.kadraLubZastepowy();
        return require(id);
    }

    @Transactional
    public PomyslZKoszyka utworz(String temat, String tresc, String dziedzina, String dzial,
                                 int priorytet, Integer przewidywanyCzas, String zalecanyOkres) {
        aktor.kadraLubZastepowy();
        if (temat == null || temat.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Temat pomysłu jest wymagany.");
        }
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO pomysl_z_koszyka
                        (temat, tresc, dziedzina, dzial, priorytet, przewidywany_czas, zalecany_okres, autor_id)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setString(1, temat.trim());
            ps.setString(2, blank(tresc));
            ps.setString(3, blank(dziedzina));
            ps.setString(4, blank(dzial));
            ps.setInt(5, priorytet);
            if (przewidywanyCzas == null) ps.setNull(6, Types.INTEGER); else ps.setInt(6, przewidywanyCzas);
            ps.setString(7, blank(zalecanyOkres));
            ps.setLong(8, aktor.wymagaj().getId());
            return ps;
        }, kh);
        return require(kh.getKey().longValue());
    }

    @Transactional
    public PomyslZKoszyka aktualizuj(Long id, String temat, String tresc, String dziedzina, String dzial,
                                     int priorytet, Integer przewidywanyCzas, String zalecanyOkres) {
        aktor.kadraLubZastepowy();
        require(id);
        if (temat == null || temat.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Temat pomysłu jest wymagany.");
        }
        jdbc.update("""
                UPDATE pomysl_z_koszyka
                   SET temat = ?, tresc = ?, dziedzina = ?, dzial = ?, priorytet = ?,
                       przewidywany_czas = ?, zalecany_okres = ?
                 WHERE id = ?
                """, temat.trim(), blank(tresc), blank(dziedzina), blank(dzial), priorytet,
                przewidywanyCzas, blank(zalecanyOkres), id);
        return require(id);
    }

    @Transactional
    public void ustawSprawnosci(Long pomyslId, List<Long> sprawnoscIds) {
        aktor.kadraLubZastepowy();
        require(pomyslId);
        jdbc.update("DELETE FROM pomysl_sprawnosc WHERE pomysl_id = ?", pomyslId);
        if (sprawnoscIds == null) return;
        for (Long sid : sprawnoscIds) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sprawnosc WHERE id = ?", Integer.class, sid);
            if (n == null || n == 0) {
                throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono sprawności " + sid);
            }
            jdbc.update("INSERT INTO pomysl_sprawnosc (pomysl_id, sprawnosc_id) VALUES (?, ?)", pomyslId, sid);
        }
    }

    @Transactional(readOnly = true)
    public List<Sprawnosc> sprawnosci(Long pomyslId) {
        aktor.kadraLubZastepowy();
        require(pomyslId);
        return jdbc.query("""
                SELECT s.* FROM sprawnosc s
                  JOIN pomysl_sprawnosc ps ON ps.sprawnosc_id = s.id
                 WHERE ps.pomysl_id = ?
                 ORDER BY s.nazwa
                """, (rs, n) -> Sprawnosc.builder()
                .id(rs.getLong("id"))
                .liczbaGwiazdek(rs.getInt("liczba_gwiazdek"))
                .nazwa(rs.getString("nazwa"))
                .dzial(rs.getString("dzial"))
                .wzorDoWyszycia(rs.getString("wzor_do_wyszycia"))
                .zadaniaDoZrealizowania(rs.getString("zadania_do_zrealizowania"))
                .build(), pomyslId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> realizacjeZastepow(Long pomyslId) {
        aktor.kadraLubZastepowy();
        require(pomyslId);
        return jdbc.query("""
                SELECT z.id, z.nazwa,
                       EXISTS (
                           SELECT 1 FROM pomysl_zastep pz
                            WHERE pz.pomysl_id = ? AND pz.zastep_id = z.id
                       ) AS zrealizowany
                  FROM zastep z
                 ORDER BY z.nazwa
                """, (rs, n) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getLong("id"));
            row.put("nazwa", rs.getString("nazwa"));
            row.put("zrealizowany", rs.getBoolean("zrealizowany"));
            return row;
        }, pomyslId);
    }

    @Transactional
    public void ustawRealizacje(Long pomyslId, Long zastepId, boolean zrealizowany) {
        aktor.kadraLubZastepowy();
        require(pomyslId);
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM zastep WHERE id = ?", Integer.class, zastepId);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono zastępu.");
        }
        if (zrealizowany) {
            jdbc.update("""
                    INSERT INTO pomysl_zastep (pomysl_id, zastep_id)
                    VALUES (?, ?)
                    ON CONFLICT DO NOTHING
                    """, pomyslId, zastepId);
        } else {
            jdbc.update(
                    "DELETE FROM pomysl_zastep WHERE pomysl_id = ? AND zastep_id = ?",
                    pomyslId, zastepId);
        }
    }

    @Transactional
    public void usun(Long id) {
        aktor.kadraLubZastepowy();
        require(id);
        jdbc.update("DELETE FROM pomysl_z_koszyka WHERE id = ?", id);
    }

    private PomyslZKoszyka require(Long id) {
        return jdbc.query(SELECT + " WHERE p.id = ?", mapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono pomysłu."));
    }

    private static LocalDateTime ldt(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v;
    }
}