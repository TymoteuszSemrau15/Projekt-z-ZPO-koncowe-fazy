package com.airline.repository;

import com.airline.model.UczestnikWidok;
import com.airline.model.Wydarzenie;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class WydarzenieRepository {

    private final JdbcTemplate jdbcTemplate;

    private static OffsetDateTime ts(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant().atOffset(ZoneOffset.UTC);
    }

    private RowMapper<Wydarzenie> mapper() {
        return (rs, rowNum) -> Wydarzenie.builder()
                .id(rs.getLong("id"))
                .tytul(rs.getString("tytul"))
                .opis(rs.getString("opis"))
                .typAkcji(rs.getString("typ_akcji"))
                .dataRozpoczecia(ts(rs.getTimestamp("data_rozpoczecia")))
                .dataZakonczenia(ts(rs.getTimestamp("data_zakonczenia")))
                .miejsce(rs.getString("miejsce"))
                .informatorTekst(rs.getString("informator_tekst"))
                .zgodaWymagana(rs.getBoolean("zgoda_wymagana"))
                .utworzonePrzezId(rs.getLong("utworzone_przez"))
                .utworzonePrzez(rs.getString("autor"))
                .mojStatus(rs.getString("moj_status"))
                .createdAt(ts(rs.getTimestamp("created_at")))
                .build();
    }

    private static final String SELECT = """
            SELECT w.*, u.username AS autor, uc.status_obecnosci AS moj_status
            FROM wydarzenie w
            JOIN app_user u ON u.id = w.utworzone_przez
            LEFT JOIN uczestnictwo_wydarzenie uc
                   ON uc.wydarzenie_id = w.id AND uc.user_id = ?
            """;

    public List<Wydarzenie> findAllForUser(Long userId) {
        return jdbcTemplate.query(SELECT + " ORDER BY w.data_rozpoczecia", mapper(), userId);
    }

    public Optional<Wydarzenie> findByIdForUser(Long id, Long userId) {
        return jdbcTemplate.query(SELECT + " WHERE w.id = ?", mapper(), userId, id).stream().findFirst();
    }

    public Long insert(Wydarzenie w) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO wydarzenie
                        (tytul, opis, typ_akcji, data_rozpoczecia, data_zakonczenia,
                         miejsce, informator_tekst, zgoda_wymagana, utworzone_przez,
                         google_uid, wymaga_doprecyzowania)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setString(1, w.getTytul());
            if (w.getOpis() == null) ps.setNull(2, Types.VARCHAR); else ps.setString(2, w.getOpis());
            ps.setString(3, w.getTypAkcji());
            ps.setTimestamp(4, Timestamp.from(w.getDataRozpoczecia().toInstant()));
            ps.setTimestamp(5, Timestamp.from(w.getDataZakonczenia().toInstant()));
            if (w.getMiejsce() == null) ps.setNull(6, Types.VARCHAR); else ps.setString(6, w.getMiejsce());
            if (w.getInformatorTekst() == null) ps.setNull(7, Types.VARCHAR); else ps.setString(7, w.getInformatorTekst());
            ps.setBoolean(8, w.isZgodaWymagana());
            ps.setLong(9, w.getUtworzonePrzezId());
            if (w.getGoogleUid() == null) ps.setNull(10, Types.VARCHAR); else ps.setString(10, w.getGoogleUid());
            ps.setBoolean(11, w.isWymagaDoprecyzowania());
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    public void update(Wydarzenie w) {
        jdbcTemplate.update("""
                UPDATE wydarzenie
                   SET tytul = ?, opis = ?, typ_akcji = ?, data_rozpoczecia = ?, data_zakonczenia = ?,
                       miejsce = ?, informator_tekst = ?, zgoda_wymagana = ?
                 WHERE id = ?
                """,
                w.getTytul(), w.getOpis(), w.getTypAkcji(),
                Timestamp.from(w.getDataRozpoczecia().toInstant()),
                Timestamp.from(w.getDataZakonczenia().toInstant()),
                w.getMiejsce(), w.getInformatorTekst(), w.isZgodaWymagana(), w.getId());
    }

    public void delete(Long id) {
        jdbcTemplate.update("DELETE FROM wydarzenie WHERE id = ?", id);
    }

    public void upsertObecnosc(Long wydarzenieId, Long userId, String status) {
        jdbcTemplate.update("""
                INSERT INTO uczestnictwo_wydarzenie (wydarzenie_id, user_id, status_obecnosci)
                VALUES (?, ?, ?)
                ON CONFLICT (wydarzenie_id, user_id)
                DO UPDATE SET status_obecnosci = EXCLUDED.status_obecnosci, updated_at = now()
                """, wydarzenieId, userId, status);
    }

    public List<UczestnikWidok> uczestnicy(Long wydarzenieId) {
        return jdbcTemplate.query("""
                SELECT a.id, a.username, a.role, uc.status_obecnosci, uc.zgoda_dostarczona
                  FROM uczestnictwo_wydarzenie uc
                  JOIN app_user a ON a.id = uc.user_id
                 WHERE uc.wydarzenie_id = ?
                 ORDER BY a.username
                """, (rs, n) -> new UczestnikWidok(
                rs.getLong("id"), rs.getString("username"), rs.getString("role"),
                rs.getString("status_obecnosci"), rs.getBoolean("zgoda_dostarczona")
        ), wydarzenieId);
    }

    public Optional<Long> idPoGoogleUid(String googleUid) {
        List<Long> ids = jdbcTemplate.query(
                "SELECT id FROM wydarzenie WHERE google_uid = ?",
                (rs, n) -> rs.getLong("id"), googleUid);
        return ids.stream().findFirst();
    }

    public Optional<Long> idBezGooglePoTytuleIStarcie(String tytul, OffsetDateTime start) {
        List<Long> ids = jdbcTemplate.query("""
                SELECT id FROM wydarzenie
                 WHERE google_uid IS NULL
                   AND lower(tytul) = lower(?)
                   AND abs(extract(epoch FROM data_rozpoczecia) - ?) < 90
                 ORDER BY id
                 LIMIT 1
                """, (rs, n) -> rs.getLong("id"), tytul, start.toEpochSecond());
        return ids.stream().findFirst();
    }

    public Optional<String> googleUid(Long id) {
        List<String> ids = jdbcTemplate.query(
                "SELECT google_uid FROM wydarzenie WHERE id = ?",
                (rs, n) -> rs.getString("google_uid"), id);
        return ids.stream().findFirst().filter(s -> s != null && !s.isBlank());
    }

    public void ustawGoogleUid(Long id, String googleUid) {
        jdbcTemplate.update("UPDATE wydarzenie SET google_uid = ? WHERE id = ?", googleUid, id);
    }

    public void aktualizujZGoogle(Long id, String tytul, String opis, String miejsce,
                                  OffsetDateTime start, OffsetDateTime end) {
        jdbcTemplate.update("""
                UPDATE wydarzenie
                   SET tytul = ?, opis = ?, miejsce = ?, data_rozpoczecia = ?, data_zakonczenia = ?
                 WHERE id = ?
                """,
                tytul, opis, miejsce,
                Timestamp.from(start.toInstant()),
                Timestamp.from(end.toInstant()),
                id);
    }

    public Optional<Long> idAdmina() {
        List<Long> ids = jdbcTemplate.query(
                "SELECT id FROM app_user WHERE role = 'ADMIN' ORDER BY id LIMIT 1",
                (rs, n) -> rs.getLong("id"));
        return ids.stream().findFirst();
    }

    public int usunSpozaKalendarza(OffsetDateTime od, OffsetDateTime doKiedy, List<String> zostawUid) {
        Timestamp a = Timestamp.from(od.toInstant());
        Timestamp b = Timestamp.from(doKiedy.toInstant());
        if (zostawUid.isEmpty()) {
            return jdbcTemplate.update("""
                    DELETE FROM wydarzenie
                     WHERE data_rozpoczecia >= ? AND data_rozpoczecia < ?
                       AND created_at < now() - interval '3 minutes'
                    """, a, b);
        }
        String znaki = String.join(",", java.util.Collections.nCopies(zostawUid.size(), "?"));
        List<Object> args = new ArrayList<>();
        args.add(a);
        args.add(b);
        args.addAll(zostawUid);
        return jdbcTemplate.update("""
                DELETE FROM wydarzenie
                 WHERE data_rozpoczecia >= ? AND data_rozpoczecia < ?
                   AND created_at < now() - interval '3 minutes'
                   AND (google_uid IS NULL OR google_uid NOT IN (%s))
                """.formatted(znaki), args.toArray());
    }
}