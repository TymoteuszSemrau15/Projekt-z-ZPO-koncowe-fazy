package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.HistoriaPrzynaleznosci;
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
public class HistoriaPrzynaleznosciService {

    public static final Set<String> TYPY = Set.of(
            "DOLACZENIE", "ZMIANA_ZASTEPU", "ZMIANA_FUNKCJI", "ZMIANA_STOPNIA", "ODEJSCIE", "POWROT");

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;

    private final RowMapper<HistoriaPrzynaleznosci> mapper = (rs, n) -> HistoriaPrzynaleznosci.builder()
            .id(rs.getLong("id"))
            .harcerzId(rs.getLong("harcerz_id"))
            .typZdarzenia(rs.getString("typ_zdarzenia"))
            .opis(rs.getString("opis"))
            .dataZdarzenia(rs.getDate("data_zdarzenia").toLocalDate())
            .utworzono(ts(rs.getTimestamp("utworzono")))
            .build();

    @Transactional(readOnly = true)
    public List<HistoriaPrzynaleznosci> lista(Long harcerzId) {
        return jdbc.query("""
                SELECT * FROM historia_przynaleznosci
                 WHERE harcerz_id = ?
                 ORDER BY data_zdarzenia DESC, id DESC
                """, mapper, harcerzId);
    }

    @Transactional
    public HistoriaPrzynaleznosci dopisz(Long harcerzId, String typ, String opis, LocalDate data) {
        aktor.kadra();
        return zapisz(harcerzId, typ, opis, data);
    }

    /** Wywołanie z innego serwisu, który sam sprawdził kadrę — nie woła Security jeszcze raz. */
    @Transactional
    public HistoriaPrzynaleznosci zapisz(Long harcerzId, String typ, String opis, LocalDate data) {
        if (typ == null || !TYPY.contains(typ)) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nieprawidłowy typ zdarzenia: " + typ);
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE id = ?", Integer.class, harcerzId);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono harcerza.");
        }
        LocalDate kiedy = data != null ? data : LocalDate.now();
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO historia_przynaleznosci (harcerz_id, typ_zdarzenia, opis, data_zdarzenia)
                    VALUES (?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, harcerzId);
            ps.setString(2, typ);
            ps.setString(3, opis == null || opis.isBlank() ? null : opis.trim());
            ps.setDate(4, Date.valueOf(kiedy));
            return ps;
        }, kh);
        long id = kh.getKey().longValue();
        return jdbc.query("SELECT * FROM historia_przynaleznosci WHERE id = ?", mapper, id).get(0);
    }

    private static OffsetDateTime ts(Timestamp t) {
        return t == null ? null : t.toInstant().atOffset(ZoneOffset.UTC);
    }
}