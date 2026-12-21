package com.airline.repository;

import com.airline.model.Sprawnosc;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class SprawnoscRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<Sprawnosc> mapper = (rs, n) -> Sprawnosc.builder()
            .id(rs.getLong("id"))
            .liczbaGwiazdek(rs.getInt("liczba_gwiazdek"))
            .nazwa(rs.getString("nazwa"))
            .dzial(rs.getString("dzial"))
            .wzorDoWyszycia(rs.getString("wzor_do_wyszycia"))
            .zadaniaDoZrealizowania(rs.getString("zadania_do_zrealizowania"))
            .build();

    public List<Sprawnosc> findAll(String dzial) {
        if (dzial == null || dzial.isBlank()) {
            return jdbc.query("SELECT * FROM sprawnosc ORDER BY dzial NULLS LAST, nazwa", mapper);
        }
        return jdbc.query("SELECT * FROM sprawnosc WHERE dzial = ? ORDER BY nazwa", mapper, dzial);
    }

    public Optional<Sprawnosc> findById(Long id) {
        return jdbc.query("SELECT * FROM sprawnosc WHERE id = ?", mapper, id).stream().findFirst();
    }

    public List<Sprawnosc> findPowiazane(Long id) {
        return jdbc.query("""
                SELECT s.* FROM sprawnosc s
                  JOIN sprawnosc_powiazanie p ON p.powiazana_sprawnosc_id = s.id
                 WHERE p.sprawnosc_id = ?
                 ORDER BY s.nazwa
                """, mapper, id);
    }

    public Sprawnosc insert(String nazwa, int gwiazdki, String dzial, String wzor, String zadania) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO sprawnosc (nazwa, liczba_gwiazdek, dzial, wzor_do_wyszycia, zadania_do_zrealizowania)
                    VALUES (?,?,?,?,?)
                    """, new String[]{"id"});
            ps.setString(1, nazwa);
            ps.setInt(2, gwiazdki);
            ps.setString(3, dzial);
            ps.setString(4, wzor);
            ps.setString(5, zadania);
            return ps;
        }, kh);
        return findById(kh.getKey().longValue()).orElseThrow();
    }

    public int update(Long id, String nazwa, int gwiazdki, String dzial, String wzor, String zadania) {
        return jdbc.update("""
                UPDATE sprawnosc
                   SET nazwa = ?, liczba_gwiazdek = ?, dzial = ?, wzor_do_wyszycia = ?, zadania_do_zrealizowania = ?
                 WHERE id = ?
                """, nazwa, gwiazdki, dzial, wzor, zadania, id);
    }

    public int powiaz(Long id, Long innaId) {
        return jdbc.update("""
                INSERT INTO sprawnosc_powiazanie (sprawnosc_id, powiazana_sprawnosc_id)
                VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, id, innaId);
    }

    public int przyznaj(Long userId, Long sprawnoscId, Long przyznalId) {
        return jdbc.update("""
                INSERT INTO uzytkownik_sprawnosc (user_id, sprawnosc_id, przyznal_id)
                VALUES (?, ?, ?)
                ON CONFLICT (user_id, sprawnosc_id) DO NOTHING
                """, userId, sprawnoscId, przyznalId);
    }

    public int odbierz(Long userId, Long sprawnoscId) {
        return jdbc.update("DELETE FROM uzytkownik_sprawnosc WHERE user_id = ? AND sprawnosc_id = ?",
                userId, sprawnoscId);
    }

    public int delete(Long id) {
        return jdbc.update("DELETE FROM sprawnosc WHERE id = ?", id);
    }
}