package com.airline.repository;

import com.airline.model.Zastep;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ZastepRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<Zastep> mapper = (rs, n) -> {
        Timestamp ts = rs.getTimestamp("utworzono");
        return Zastep.builder()
                .id(rs.getLong("id"))
                .nazwa(rs.getString("nazwa"))
                .listaObrzedow(rs.getString("lista_obrzedow"))
                .terminZbiorek(rs.getString("termin_zbiorek"))
                .listaZrealizowanychZbiorek(rs.getString("lista_zrealizowanych_zbiorek"))
                .utworzono(ts != null ? ts.toLocalDateTime() : null)
                .build();
    };

    public List<Zastep> findAll() {
        return jdbc.query("SELECT * FROM zastep ORDER BY nazwa", mapper);
    }

    public Optional<Zastep> findById(Long id) {
        return jdbc.query("SELECT * FROM zastep WHERE id = ?", mapper, id).stream().findFirst();
    }

    public Zastep insert(String nazwa, String listaObrzedow, String terminZbiorek) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zastep (nazwa, lista_obrzedow, termin_zbiorek) VALUES (?,?,?)",
                    new String[]{"id"});
            ps.setString(1, nazwa);
            ps.setString(2, listaObrzedow);
            ps.setString(3, terminZbiorek);
            return ps;
        }, kh);
        return findById(kh.getKey().longValue()).orElseThrow();
    }

    public int update(Long id, String nazwa, String listaObrzedow, String terminZbiorek, String zrealizowane) {
        return jdbc.update("""
                UPDATE zastep
                   SET nazwa = ?, lista_obrzedow = ?, termin_zbiorek = ?, lista_zrealizowanych_zbiorek = ?
                 WHERE id = ?
                """, nazwa, listaObrzedow, terminZbiorek, zrealizowane, id);
    }

    public int delete(Long id) {
        return jdbc.update("DELETE FROM zastep WHERE id = ?", id);
    }
}