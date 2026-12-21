package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.HarcerzWidok;
import com.airline.model.Zastep;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataAccessException;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ZastepService {

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;
    private final HarcerzService harcerze;

    private final RowMapper<Zastep> mapper = (rs, n) -> Zastep.builder()
            .id(rs.getLong("id"))
            .nazwa(rs.getString("nazwa"))
            .listaObrzedow(rs.getString("lista_obrzedow"))
            .terminZbiorek(rs.getString("termin_zbiorek"))
            .zdjecie(rs.getString("zdjecie"))
            .zastepowyId(rs.getObject("zastepowy_id", Long.class))
            .listaZrealizowanychZbiorek(rs.getString("lista_zrealizowanych_zbiorek"))
            .utworzono(ldt(rs.getTimestamp("utworzono")))
            .build();

    @Transactional(readOnly = true)
    public List<Zastep> lista() {
        aktor.wymagaj();
        return jdbc.query("SELECT * FROM zastep ORDER BY nazwa", mapper);
    }

    @Transactional(readOnly = true)
    public Zastep get(Long id) {
        aktor.wymagaj();
        return require(id);
    }

    @Transactional(readOnly = true)
    public List<HarcerzWidok> czlonkowie(Long zastepId) {
        require(zastepId);
        return harcerze.czlonkowieZastepu(zastepId);
    }

    @Transactional
    public Zastep utworz(String nazwa, String listaObrzedow, String terminZbiorek) {
        aktor.kadra();
        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa zastępu jest wymagana.");
        }
        try {
            Long id = jdbc.queryForObject("""
                    INSERT INTO zastep (nazwa, lista_obrzedow, termin_zbiorek)
                    VALUES (?, ?, ?)
                    RETURNING id
                    """, Long.class, nazwa.trim(), blank(listaObrzedow), blank(terminZbiorek));
            return require(id);
        } catch (DataIntegrityViolationException e) {
            throw new HttpException(HttpStatus.CONFLICT, "Zastęp o tej nazwie już istnieje.");
        } catch (DataAccessException e) {
            throw new HttpException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Nie udało się zapisać zastępu: " + e.getMostSpecificCause().getMessage());
        }
    }

    @Transactional
    public Zastep aktualizuj(Long id, String nazwa, String listaObrzedow,
                             String terminZbiorek, String listaZrealizowanych) {
        aktor.kadraLubZastepowy();
        require(id);
        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa zastępu jest wymagana.");
        }
        if (!aktor.kadraZalogowana()) {
            jdbc.update("""
                    UPDATE zastep
                       SET lista_obrzedow = ?, termin_zbiorek = ?
                     WHERE id = ?
                    """, blank(listaObrzedow), blank(terminZbiorek), id);
        } else {
            jdbc.update("""
                    UPDATE zastep
                       SET nazwa = ?, lista_obrzedow = ?, termin_zbiorek = ?
                     WHERE id = ?
                    """, nazwa.trim(), blank(listaObrzedow), blank(terminZbiorek), id);
        }
        return require(id);
    }

    @Transactional
    public Zastep ustawZdjecie(Long id, String zdjecie) {
        aktor.kadra();
        require(id);
        jdbc.update("UPDATE zastep SET zdjecie = ? WHERE id = ?", blank(zdjecie), id);
        return require(id);
    }

    @Transactional
    public Zastep ustawZastepowego(Long id, Long harcerzId) {
        aktor.kadra();
        require(id);
        if (harcerzId == null) {
            jdbc.update("UPDATE zastep SET zastepowy_id = NULL WHERE id = ?", id);
            return require(id);
        }
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM app_user WHERE id = ?", Integer.class, harcerzId);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono harcerza.");
        }
        jdbc.update("UPDATE zastep SET zastepowy_id = ? WHERE id = ?", harcerzId, id);
        jdbc.update(
                "UPDATE app_user SET zastep_id = ?, updated_at = now() WHERE id = ?",
                id, harcerzId);
        return require(id);
    }


    @Transactional
    public void usun(Long id) {
        aktor.kadra();
        require(id);
        jdbc.update("UPDATE app_user SET zastep_id = NULL, updated_at = now() WHERE zastep_id = ?", id);
        jdbc.update("DELETE FROM zastep WHERE id = ?", id);
    }

    private Zastep require(Long id) {
        return jdbc.query("SELECT * FROM zastep WHERE id = ?", mapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono zastępu."));
    }

    private static LocalDateTime ldt(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v;
    }
}