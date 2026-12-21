package com.airline.repository;

import com.airline.model.Rozkaz;
import com.airline.model.RozkazKategoria;
import com.airline.model.Sprawnosc;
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
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class RozkazRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<Rozkaz> rozkazMapper = (rs, n) -> {
        Date data = rs.getDate("data_utworzenia");
        Timestamp ts = rs.getTimestamp("utworzono");
        return Rozkaz.builder()
                .id(rs.getLong("id"))
                .tworcaId(rs.getObject("tworca_id", Long.class))
                .tworcaUsername(rs.getString("tworca_username"))
                .dataUtworzenia(data != null ? data.toLocalDate() : null)
                .jednostka(rs.getString("jednostka"))
                .numerRozkazu(rs.getString("numer_rozkazu"))
                .miejsce(rs.getString("miejsce"))
                .preambula(rs.getString("preambula"))
                .podpisInstruktora(rs.getString("podpis_instruktora"))
                .utworzono(ts != null ? ts.toLocalDateTime() : null)
                .build();
    };

    private final RowMapper<RozkazKategoria> kategoriaMapper = (rs, n) -> RozkazKategoria.builder()
            .id(rs.getLong("id"))
            .rozkazId(rs.getLong("rozkaz_id"))
            .nazwa(rs.getString("nazwa"))
            .tresc(rs.getString("tresc"))
            .kolejnosc(rs.getInt("kolejnosc"))
            .build();

    private final RowMapper<Sprawnosc> sprawnoscMapper = (rs, n) -> Sprawnosc.builder()
            .id(rs.getLong("id"))
            .liczbaGwiazdek(rs.getInt("liczba_gwiazdek"))
            .nazwa(rs.getString("nazwa"))
            .dzial(rs.getString("dzial"))
            .wzorDoWyszycia(rs.getString("wzor_do_wyszycia"))
            .zadaniaDoZrealizowania(rs.getString("zadania_do_zrealizowania"))
            .build();

    private static final String SELECT = """
            SELECT r.*, u.username AS tworca_username
              FROM rozkaz r
              LEFT JOIN app_user u ON u.id = r.tworca_id
            """;

    public List<Rozkaz> findAll() {
        return jdbc.query(SELECT + " ORDER BY r.data_utworzenia DESC NULLS LAST, r.id DESC", rozkazMapper);
    }

    public Optional<Rozkaz> findById(Long id) {
        return jdbc.query(SELECT + " WHERE r.id = ?", rozkazMapper, id).stream().findFirst();
    }

    public Rozkaz insert(Long tworcaId, String numer, String jednostka, String miejsce,
                         String preambula, String podpis, LocalDate data) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO rozkaz
                        (tworca_id, data_utworzenia, jednostka, numer_rozkazu, miejsce, preambula, podpis_instruktora)
                    VALUES (?,?,?,?,?,?,?)
                    """, new String[]{"id"});
            if (tworcaId == null) ps.setNull(1, Types.BIGINT); else ps.setLong(1, tworcaId);
            if (data == null) ps.setNull(2, Types.DATE); else ps.setDate(2, Date.valueOf(data));
            ps.setString(3, jednostka);
            ps.setString(4, numer);
            ps.setString(5, miejsce);
            ps.setString(6, preambula);
            ps.setString(7, podpis);
            return ps;
        }, kh);
        return findById(kh.getKey().longValue()).orElseThrow();
    }

    public int update(Long id, String numer, String jednostka, String miejsce,
                      String preambula, String podpis, LocalDate data) {
        return jdbc.update("""
                UPDATE rozkaz
                   SET numer_rozkazu = ?, jednostka = ?, miejsce = ?, preambula = ?,
                       podpis_instruktora = ?, data_utworzenia = ?
                 WHERE id = ?
                """, numer, jednostka, miejsce, preambula, podpis,
                data == null ? null : Date.valueOf(data), id);
    }

    public int delete(Long id) {
        return jdbc.update("DELETE FROM rozkaz WHERE id = ?", id);
    }

    public List<RozkazKategoria> findKategorie(Long rozkazId) {
        return jdbc.query("SELECT * FROM rozkaz_kategoria WHERE rozkaz_id = ? ORDER BY kolejnosc, id",
                kategoriaMapper, rozkazId);
    }

    public RozkazKategoria insertKategoria(Long rozkazId, String nazwa, String tresc, int kolejnosc) {
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO rozkaz_kategoria (rozkaz_id, nazwa, tresc, kolejnosc) VALUES (?,?,?,?)
                    """, new String[]{"id"});
            ps.setLong(1, rozkazId);
            ps.setString(2, nazwa);
            ps.setString(3, tresc);
            ps.setInt(4, kolejnosc);
            return ps;
        }, kh);
        long id = kh.getKey().longValue();
        return jdbc.query("SELECT * FROM rozkaz_kategoria WHERE id = ?", kategoriaMapper, id).get(0);
    }

    public int deleteKategoria(Long kategoriaId) {
        return jdbc.update("DELETE FROM rozkaz_kategoria WHERE id = ?", kategoriaId);
    }

    public int powiazSprawnosc(Long rozkazId, Long sprawnoscId) {
        return jdbc.update("""
                INSERT INTO rozkaz_sprawnosc (rozkaz_id, sprawnosc_id) VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, rozkazId, sprawnoscId);
    }

    public int powiazProbe(Long rozkazId, Long probaId) {
        return jdbc.update("""
                INSERT INTO rozkaz_ukonczona_proba (rozkaz_id, proba_id) VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, rozkazId, probaId);
    }

    public List<Sprawnosc> findSprawnosci(Long rozkazId) {
        return jdbc.query("""
                SELECT s.* FROM sprawnosc s
                  JOIN rozkaz_sprawnosc rs ON rs.sprawnosc_id = s.id
                 WHERE rs.rozkaz_id = ?
                 ORDER BY s.nazwa
                """, sprawnoscMapper, rozkazId);
    }

    public List<Long> findProby(Long rozkazId) {
        return jdbc.query("SELECT proba_id FROM rozkaz_ukonczona_proba WHERE rozkaz_id = ?",
                (rs, n) -> rs.getLong("proba_id"), rozkazId);
    }
}