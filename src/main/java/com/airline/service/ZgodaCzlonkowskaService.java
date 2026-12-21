package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.ZgodaCzlonkowska;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ZgodaCzlonkowskaService {

    private static final Set<String> TYPY = Set.of("CZLONKOWSKA", "RODO", "WIZERUNEK", "MEDYCZNA", "INNA");

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;

    private final RowMapper<ZgodaCzlonkowska> mapper = (rs, n) -> ZgodaCzlonkowska.builder()
            .id(rs.getLong("id"))
            .harcerzId(rs.getLong("harcerz_id"))
            .typ(rs.getString("typ"))
            .tresc(rs.getString("tresc"))
            .plikUrl(rs.getString("plik_url"))
            .dostarczona(rs.getBoolean("dostarczona"))
            .dataDostarczenia(rs.getDate("data_dostarczenia") == null
                    ? null : rs.getDate("data_dostarczenia").toLocalDate())
            .createdAt(ts(rs.getTimestamp("created_at")))
            .build();

    @Transactional(readOnly = true)
    public List<ZgodaCzlonkowska> lista(Long harcerzId) {
        return jdbc.query("""
                SELECT * FROM zgoda_czlonkowska
                 WHERE harcerz_id = ?
                 ORDER BY created_at
                """, mapper, harcerzId);
    }

    @Transactional
    public ZgodaCzlonkowska dodaj(Long harcerzId, String typ, String tresc, String plikUrl, boolean dostarczona) {
        aktor.kadra();
        if (typ == null || !TYPY.contains(typ)) {
            throw new HttpException(HttpStatus.BAD_REQUEST,
                    "Typ zgody: CZLONKOWSKA, RODO, WIZERUNEK, MEDYCZNA albo INNA.");
        }
        istnieje(harcerzId);
        var kh = new GeneratedKeyHolder();
        LocalDate data = dostarczona ? LocalDate.now() : null;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO zgoda_czlonkowska
                        (harcerz_id, typ, tresc, plik_url, dostarczona, data_dostarczenia)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, harcerzId);
            ps.setString(2, typ);
            ps.setString(3, blank(tresc));
            ps.setString(4, blank(plikUrl));
            ps.setBoolean(5, dostarczona);
            if (data == null) ps.setNull(6, java.sql.Types.DATE); else ps.setDate(6, Date.valueOf(data));
            return ps;
        }, kh);
        return require(kh.getKey().longValue());
    }

    @Transactional
    public ZgodaCzlonkowska oznaczDostarczona(Long id, boolean dostarczona) {
        aktor.kadra();
        require(id);
        if (dostarczona) {
            jdbc.update("""
                    UPDATE zgoda_czlonkowska
                       SET dostarczona = TRUE, data_dostarczenia = CURRENT_DATE
                     WHERE id = ?
                    """, id);
        } else {
            jdbc.update("""
                    UPDATE zgoda_czlonkowska
                       SET dostarczona = FALSE, data_dostarczenia = NULL
                     WHERE id = ?
                    """, id);
        }
        return require(id);
    }

    @Transactional
    public void usun(Long id) {
        aktor.kadra();
        require(id);
        jdbc.update("DELETE FROM zgoda_czlonkowska WHERE id = ?", id);
    }

    private ZgodaCzlonkowska require(Long id) {
        return jdbc.query("SELECT * FROM zgoda_czlonkowska WHERE id = ?", mapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono zgody."));
    }

    private void istnieje(Long userId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE id = ?", Integer.class, userId);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono harcerza.");
        }
    }

    private static OffsetDateTime ts(Timestamp t) {
        return t == null ? null : t.toInstant().atOffset(ZoneOffset.UTC);
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v;
    }
}