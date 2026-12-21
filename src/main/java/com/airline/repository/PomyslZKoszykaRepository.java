package com.airline.repository;

import com.airline.model.PomyslZKoszyka;
import com.airline.model.Sprawnosc;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class PomyslZKoszykaRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<PomyslZKoszyka> mapper = (rs, n) -> {
        Timestamp ts = rs.getTimestamp("utworzono");
        return PomyslZKoszyka.builder()
                .id(rs.getLong("id"))
                .priorytet(rs.getInt("priorytet"))
                .dziedzina(rs.getString("dziedzina"))
                .dzial(rs.getString("dzial"))
                .autorId(rs.getObject("autor_id", Long.class))
                .autorUsername(rs.getString("autor_username"))
                .temat(rs.getString("temat"))
                .tresc(rs.getString("tresc"))
                .przewidywanyCzas(rs.getObject("przewidywany_czas", Integer.class))
                .zalecanyOkres(rs.getString("zalecany_okres"))
                .utworzono(ts != null ? ts.toLocalDateTime() : null)
                .build();
    };

    private final RowMapper<Sprawnosc> sprawnoscMapper = (rs, n) -> Sprawnosc.builder()
            .id(rs.getLong("id"))
            .liczbaGwiazdek(rs.getInt("liczba_gwiazdek"))
            .nazwa(rs.getString("nazwa"))
            .dzial(rs.getString("dzial"))
            .wzorDoWyszycia(rs.getString("wzor_do_wyszycia"))
            .zadaniaDoZrealizowania(rs.getString("zadania_do_zrealizowania"))
            .build();

    private static final String SELECT = """
            SELECT p.*, u.username AS autor_username
              FROM pomysl_z_koszyka p
              LEFT JOIN app_user u ON u.id = p.autor_id
            """;

    public List<PomyslZKoszyka> findAll(String dziedzina, String q) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (dziedzina != null && !dziedzina.isBlank()) {
            sql.append(" AND p.dziedzina = ?");
            args.add(dziedzina);
        }
        if (q != null && !q.isBlank()) {
            sql.append(" AND LOWER(CONCAT_WS(' ', p.temat, COALESCE(p.tresc,''))) LIKE ?");
            args.add("%" + q.trim().toLowerCase() + "%");
        }
        sql.append(" ORDER BY p.priorytet DESC, p.utworzono DESC");
        return jdbc.query(sql.toString(), mapper, args.toArray());
    }

    public Optional<PomyslZKoszyka> findById(Long id) {
        return jdbc.query(SELECT + " WHERE p.id = ?", mapper, id).stream().findFirst();
    }

    public PomyslZKoszyka insert(Long autorId, String temat, String tresc, String dziedzina, String dzial,
                                 int priorytet, Integer przewidywanyCzas, String zalecanyOkres) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO pomysl_z_koszyka
                        (autor_id, temat, tresc, dziedzina, dzial, priorytet, przewidywany_czas, zalecany_okres)
                    VALUES (?,?,?,?,?,?,?,?)
                    """, new String[]{"id"});
            if (autorId == null) ps.setNull(1, Types.BIGINT); else ps.setLong(1, autorId);
            ps.setString(2, temat);
            ps.setString(3, tresc);
            ps.setString(4, dziedzina);
            ps.setString(5, dzial);
            ps.setInt(6, priorytet);
            if (przewidywanyCzas == null) ps.setNull(7, Types.INTEGER); else ps.setInt(7, przewidywanyCzas);
            ps.setString(8, zalecanyOkres);
            return ps;
        }, kh);
        return findById(kh.getKey().longValue()).orElseThrow();
    }

    public int update(Long id, String temat, String tresc, String dziedzina, String dzial,
                      int priorytet, Integer przewidywanyCzas, String zalecanyOkres) {
        return jdbc.update("""
                UPDATE pomysl_z_koszyka
                   SET temat = ?, tresc = ?, dziedzina = ?, dzial = ?,
                       priorytet = ?, przewidywany_czas = ?, zalecany_okres = ?
                 WHERE id = ?
                """, temat, tresc, dziedzina, dzial, priorytet, przewidywanyCzas, zalecanyOkres, id);
    }

    public int delete(Long id) {
        return jdbc.update("DELETE FROM pomysl_z_koszyka WHERE id = ?", id);
    }

    public void replaceSprawnosci(Long pomyslId, List<Long> sprawnoscIds) {
        jdbc.update("DELETE FROM pomysl_sprawnosc WHERE pomysl_id = ?", pomyslId);
        if (sprawnoscIds == null) return;
        for (Long sid : sprawnoscIds) {
            jdbc.update("INSERT INTO pomysl_sprawnosc (pomysl_id, sprawnosc_id) VALUES (?, ?)", pomyslId, sid);
        }
    }

    public List<Sprawnosc> findSprawnosci(Long pomyslId) {
        return jdbc.query("""
                SELECT s.* FROM sprawnosc s
                  JOIN pomysl_sprawnosc ps ON ps.sprawnosc_id = s.id
                 WHERE ps.pomysl_id = ?
                 ORDER BY s.nazwa
                """, sprawnoscMapper, pomyslId);
    }
}