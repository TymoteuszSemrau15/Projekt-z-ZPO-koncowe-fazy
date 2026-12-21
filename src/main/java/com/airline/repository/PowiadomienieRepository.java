package com.airline.repository;

import com.airline.model.Powiadomienie;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class PowiadomienieRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<Powiadomienie> mapper = (rs, n) -> {
        Timestamp ts = rs.getTimestamp("utworzono");
        return Powiadomienie.builder()
                .id(rs.getLong("id"))
                .odbiorcaId(rs.getLong("odbiorca_id"))
                .typ(rs.getString("typ"))
                .tytul(rs.getString("tytul"))
                .tresc(rs.getString("tresc"))
                .powiazanieTyp(rs.getString("powiazanie_typ"))
                .powiazanieId(rs.getObject("powiazanie_id", Long.class))
                .przeczytane(rs.getBoolean("przeczytane"))
                .utworzono(ts == null ? null : ts.toInstant().atOffset(ZoneOffset.UTC))
                .build();
    };

    public List<Powiadomienie> lista(Long odbiorcaId) {
        return jdbc.query("""
                SELECT * FROM powiadomienie
                 WHERE odbiorca_id = ?
                 ORDER BY przeczytane, utworzono DESC
                 LIMIT 100
                """, mapper, odbiorcaId);
    }

    public int nieprzeczytane(Long odbiorcaId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM powiadomienie WHERE odbiorca_id = ? AND przeczytane = FALSE",
                Integer.class, odbiorcaId);
        return n == null ? 0 : n;
    }

    public int oznacz(Long id, Long odbiorcaId) {
        return jdbc.update(
                "UPDATE powiadomienie SET przeczytane = TRUE WHERE id = ? AND odbiorca_id = ?",
                id, odbiorcaId);
    }

    public int oznaczWszystkie(Long odbiorcaId) {
        return jdbc.update(
                "UPDATE powiadomienie SET przeczytane = TRUE WHERE odbiorca_id = ? AND przeczytane = FALSE",
                odbiorcaId);
    }

    public boolean wstawRaz(Long odbiorcaId, String typ, String tytul, String tresc,
                            String powiazanieTyp, Long powiazanieId, String klucz) {
        Integer jest = jdbc.queryForObject(
                "SELECT COUNT(*) FROM powiadomienie WHERE odbiorca_id = ? AND klucz = ?",
                Integer.class, odbiorcaId, klucz);
        if (jest != null && jest > 0) return false;
        wstaw(odbiorcaId, typ, tytul, tresc, powiazanieTyp, powiazanieId, klucz);
        return true;
    }

    public long wstawWiadomosc(Long odbiorcaId, String tytul, String tresc) {
        return wstaw(odbiorcaId, "WIADOMOSC", tytul, tresc, null, null, null);
    }

    private long wstaw(Long odbiorcaId, String typ, String tytul, String tresc,
                       String powiazanieTyp, Long powiazanieId, String klucz) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO powiadomienie
                        (odbiorca_id, typ, tytul, tresc, powiazanie_typ, powiazanie_id, klucz)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, odbiorcaId);
            ps.setString(2, typ);
            ps.setString(3, tytul);
            ps.setString(4, tresc);
            ps.setString(5, powiazanieTyp);
            if (powiazanieId == null) ps.setNull(6, java.sql.Types.BIGINT);
            else ps.setLong(6, powiazanieId);
            ps.setString(7, klucz);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }
}