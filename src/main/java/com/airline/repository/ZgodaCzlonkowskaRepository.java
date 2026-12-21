package com.airline.repository;

import com.airline.model.ZgodaCzlonkowska;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ZgodaCzlonkowskaRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<ZgodaCzlonkowska> mapper = (rs, n) -> {
        Date d = rs.getDate("data_dostarczenia");
        Timestamp c = rs.getTimestamp("created_at");
        return ZgodaCzlonkowska.builder()
                .id(rs.getLong("id"))
                .harcerzId(rs.getLong("harcerz_id"))
                .typ(rs.getString("typ"))
                .tresc(rs.getString("tresc"))
                .plikUrl(rs.getString("plik_url"))
                .dostarczona(rs.getBoolean("dostarczona"))
                .dataDostarczenia(d != null ? d.toLocalDate() : null)
                .createdAt(c != null ? c.toInstant().atOffset(ZoneOffset.UTC) : null)
                .build();
    };

    public List<ZgodaCzlonkowska> findByHarcerz(Long harcerzId) {
        return jdbc.query("SELECT * FROM zgoda_czlonkowska WHERE harcerz_id = ? ORDER BY id", mapper, harcerzId);
    }

    public Optional<ZgodaCzlonkowska> findById(Long id) {
        return jdbc.query("SELECT * FROM zgoda_czlonkowska WHERE id = ?", mapper, id).stream().findFirst();
    }

    public ZgodaCzlonkowska insert(Long harcerzId, String typ, String tresc, String plikUrl, boolean dostarczona) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO zgoda_czlonkowska
                        (harcerz_id, typ, tresc, plik_url, dostarczona, data_dostarczenia)
                    VALUES (?,?,?,?,?, CASE WHEN ? THEN CURRENT_DATE ELSE NULL END)
                    """, new String[]{"id"});
            ps.setLong(1, harcerzId);
            ps.setString(2, typ);
            ps.setString(3, tresc);
            ps.setString(4, plikUrl);
            ps.setBoolean(5, dostarczona);
            ps.setBoolean(6, dostarczona);
            return ps;
        }, kh);
        return findById(kh.getKey().longValue()).orElseThrow();
    }

    public int oznaczDostarczona(Long id, boolean dostarczona) {
        return jdbc.update("""
                UPDATE zgoda_czlonkowska
                   SET dostarczona = ?,
                       data_dostarczenia = CASE WHEN ? THEN CURRENT_DATE ELSE NULL END
                 WHERE id = ?
                """, dostarczona, dostarczona, id);
    }

    public int delete(Long id) {
        return jdbc.update("DELETE FROM zgoda_czlonkowska WHERE id = ?", id);
    }
}