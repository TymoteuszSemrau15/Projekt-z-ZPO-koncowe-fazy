package com.airline.repository;

import com.airline.model.HistoriaPrzynaleznosci;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class HistoriaPrzynaleznosciRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<HistoriaPrzynaleznosci> mapper = (rs, n) -> {
        Date d = rs.getDate("data_zdarzenia");
        Timestamp ts = rs.getTimestamp("utworzono");
        return HistoriaPrzynaleznosci.builder()
                .id(rs.getLong("id"))
                .harcerzId(rs.getLong("harcerz_id"))
                .typZdarzenia(rs.getString("typ_zdarzenia"))
                .opis(rs.getString("opis"))
                .dataZdarzenia(d != null ? d.toLocalDate() : null)
                .utworzono(ts != null ? ts.toInstant().atOffset(ZoneOffset.UTC) : null)
                .build();
    };

    public List<HistoriaPrzynaleznosci> findByHarcerz(Long harcerzId) {
        return jdbc.query("""
                SELECT * FROM historia_przynaleznosci
                 WHERE harcerz_id = ?
                 ORDER BY data_zdarzenia DESC, id DESC
                """, mapper, harcerzId);
    }

    public Optional<HistoriaPrzynaleznosci> findById(Long id) {
        return jdbc.query("SELECT * FROM historia_przynaleznosci WHERE id = ?", mapper, id).stream().findFirst();
    }

    public HistoriaPrzynaleznosci insert(Long harcerzId, String typ, String opis, LocalDate data) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO historia_przynaleznosci (harcerz_id, typ_zdarzenia, opis, data_zdarzenia)
                    VALUES (?,?,?, COALESCE(?, CURRENT_DATE))
                    """, new String[]{"id"});
            ps.setLong(1, harcerzId);
            ps.setString(2, typ);
            ps.setString(3, opis);
            if (data == null) ps.setNull(4, Types.DATE); else ps.setDate(4, Date.valueOf(data));
            return ps;
        }, kh);
        return findById(kh.getKey().longValue()).orElseThrow();
    }
}