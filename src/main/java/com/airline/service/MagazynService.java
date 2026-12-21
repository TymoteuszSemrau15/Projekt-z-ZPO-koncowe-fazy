package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.Magazyn;
import com.airline.model.PrzedmiotMagazynowy;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MagazynService {

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;

    public record Klucz(Long userId, String username, String wyswietlanaNazwa) {}

    public record Osoba(
            Long id,
            String username,
            String imie,
            String miano,
            String nazwisko,
            String wyswietlanaNazwa
    ) {}

    private static final DateTimeFormatter CSV_DATA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final RowMapper<Magazyn> magazynMapper = (rs, n) -> {
        String imie = rs.getString("kwatermistrz_imie");
        String miano = rs.getString("kwatermistrz_miano");
        String nazwisko = rs.getString("kwatermistrz_nazwisko");
        String username = rs.getString("kwatermistrz_username");
        return Magazyn.builder()
                .id(rs.getLong("id"))
                .kwatermistrzId(rs.getObject("kwatermistrz_id", Long.class))
                .kwatermistrzUsername(username)
                .kwatermistrzImie(imie)
                .kwatermistrzMiano(miano)
                .kwatermistrzNazwisko(nazwisko)
                .kwatermistrzNazwa(wyswietl(imie, miano, nazwisko, username))
                .nazwa(rs.getString("nazwa"))
                .utworzono(ldt(rs.getTimestamp("utworzono")))
                .build();
    };

    private final RowMapper<PrzedmiotMagazynowy> przedmiotMapper = (rs, n) -> PrzedmiotMagazynowy.builder()
            .id(rs.getLong("id"))
            .magazynId(rs.getObject("magazyn_id", Long.class))
            .nazwa(rs.getString("nazwa"))
            .kategoria(rs.getString("kategoria"))
            .opisMiejsca(rs.getString("opis_miejsca"))
            .szacowanaWartosc(rs.getBigDecimal("szacowana_wartosc"))
            .utworzono(ldt(rs.getTimestamp("utworzono")))
            .build();

    private final RowMapper<Osoba> osobaMapper = (rs, n) -> {
        String imie = rs.getString("imie");
        String miano = rs.getString("miano");
        String nazwisko = rs.getString("nazwisko");
        String username = rs.getString("username");
        return new Osoba(
                rs.getLong("id"),
                username,
                imie,
                miano,
                nazwisko,
                wyswietl(imie, miano, nazwisko, username)
        );
    };

    private static final String MAGAZYN_SQL = """
            SELECT m.id,
                   m.kwatermistrz_id,
                   m.nazwa,
                   m.utworzono,
                   u.username AS kwatermistrz_username,
                   u.imie     AS kwatermistrz_imie,
                   u.miano    AS kwatermistrz_miano,
                   u.nazwisko AS kwatermistrz_nazwisko
              FROM magazyn m
              LEFT JOIN app_user u ON u.id = m.kwatermistrz_id
            """;

    @Transactional(readOnly = true)
    public List<Magazyn> lista() {
        aktor.kadra();
        return jdbc.query(MAGAZYN_SQL + " ORDER BY m.id", magazynMapper);
    }

    /** W drużynie jest jeden magazyn — zwraca go, albo 404 gdy jeszcze nie powstał. */
    @Transactional(readOnly = true)
    public Magazyn aktualny() {
        aktor.kadra();
        return jdbc.query(MAGAZYN_SQL + " ORDER BY m.id LIMIT 1", magazynMapper).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono magazynu."));
    }

    @Transactional(readOnly = true)
    public Magazyn get(Long id) {
        aktor.kadra();
        return requireMagazyn(id);
    }

    @Transactional
    public Magazyn utworz(String nazwa, Long kwatermistrzId) {
        aktor.kadra();
        Integer ile = jdbc.queryForObject("SELECT COUNT(*) FROM magazyn", Integer.class);
        if (ile != null && ile > 0) {
            throw new HttpException(HttpStatus.CONFLICT,
                    "Magazyn jest jeden. Edytuj istniejący zamiast dodawać kolejny.");
        }
        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa magazynu jest wymagana.");
        }
        if (kwatermistrzId != null) istniejeUser(kwatermistrzId);
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO magazyn (nazwa, kwatermistrz_id) VALUES (?, ?)
                    """, new String[]{"id"});
            ps.setString(1, nazwa.trim());
            if (kwatermistrzId == null) ps.setNull(2, Types.BIGINT);
            else ps.setLong(2, kwatermistrzId);
            return ps;
        }, kh);
        return requireMagazyn(kh.getKey().longValue());
    }

    @Transactional
    public Magazyn aktualizuj(Long magazynId, String nazwa, Long kwatermistrzId) {
        aktor.kadra();
        requireMagazyn(magazynId);
        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa magazynu jest wymagana.");
        }
        if (kwatermistrzId != null) istniejeUser(kwatermistrzId);
        jdbc.update("""
                UPDATE magazyn
                   SET nazwa = ?, kwatermistrz_id = ?
                 WHERE id = ?
                """, nazwa.trim(), kwatermistrzId, magazynId);
        return requireMagazyn(magazynId);
    }

    @Transactional
    public Magazyn ustawKwatermistrza(Long magazynId, Long userId) {
        aktor.kadra();
        requireMagazyn(magazynId);
        if (userId != null) istniejeUser(userId);
        jdbc.update("UPDATE magazyn SET kwatermistrz_id = ? WHERE id = ?", userId, magazynId);
        return requireMagazyn(magazynId);
    }

    @Transactional
    public void usun(Long magazynId) {
        aktor.kadra();
        requireMagazyn(magazynId);
        Integer przedmioty = jdbc.queryForObject(
                "SELECT COUNT(*) FROM przedmiot_magazynowy WHERE magazyn_id = ?",
                Integer.class, magazynId);
        if (przedmioty != null && przedmioty > 0) {
            throw new HttpException(HttpStatus.CONFLICT,
                    "Nie można usunąć magazynu, dopóki są w nim przedmioty.");
        }
        Integer klucze = jdbc.queryForObject(
                "SELECT COUNT(*) FROM magazyn_klucz WHERE magazyn_id = ?",
                Integer.class, magazynId);
        if (klucze != null && klucze > 0) {
            throw new HttpException(HttpStatus.CONFLICT,
                    "Nie można usunąć magazynu, dopóki ktoś ma do niego klucz.");
        }
        jdbc.update("DELETE FROM magazyn WHERE id = ?", magazynId);
    }

    @Transactional(readOnly = true)
    public List<Osoba> osoby() {
        aktor.kadra();
        return jdbc.query("""
                SELECT id, username, imie, miano, nazwisko
                  FROM app_user
                 WHERE enabled = TRUE
                 ORDER BY nazwisko NULLS LAST, imie NULLS LAST, username
                """, osobaMapper);
    }

    @Transactional(readOnly = true)
    public List<String> kategorie() {
        aktor.kadra();
        return jdbc.query("""
                SELECT nazwa
                  FROM magazyn_kategoria
                 ORDER BY LOWER(nazwa)
                """, (rs, n) -> rs.getString("nazwa"));
    }

    @Transactional
    public List<String> dodajKategorie(String nazwa) {
        aktor.kadra();
        kanonicznaKategoria(nazwa);
        return kategorie();
    }

    @Transactional(readOnly = true)
    public List<Klucz> klucze(Long magazynId) {
        aktor.kadra();
        requireMagazyn(magazynId);
        return jdbc.query("""
                SELECT u.id, u.username, u.imie, u.miano, u.nazwisko
                  FROM magazyn_klucz k
                  JOIN app_user u ON u.id = k.user_id
                 WHERE k.magazyn_id = ?
                 ORDER BY u.nazwisko NULLS LAST, u.imie NULLS LAST, u.username
                """, (rs, n) -> new Klucz(
                rs.getLong("id"),
                rs.getString("username"),
                wyswietl(rs.getString("imie"), rs.getString("miano"), rs.getString("nazwisko"), rs.getString("username"))
        ), magazynId);
    }

    @Transactional
    public void nadajKlucz(Long magazynId, Long userId) {
        aktor.kadra();
        requireMagazyn(magazynId);
        if (userId == null) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Wybierz osobę z listy.");
        }
        istniejeUser(userId);
        Integer juz = jdbc.queryForObject(
                "SELECT COUNT(*) FROM magazyn_klucz WHERE magazyn_id = ? AND user_id = ?",
                Integer.class, magazynId, userId);
        if (juz != null && juz > 0) {
            throw new HttpException(HttpStatus.CONFLICT, "Ta osoba już posiada klucz.");
        }
        jdbc.update("""
                INSERT INTO magazyn_klucz (magazyn_id, user_id) VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, magazynId, userId);
    }

    @Transactional
    public void odbierzKlucz(Long magazynId, Long userId) {
        aktor.kadra();
        jdbc.update("DELETE FROM magazyn_klucz WHERE magazyn_id = ? AND user_id = ?", magazynId, userId);
    }

    @Transactional(readOnly = true)
    public List<PrzedmiotMagazynowy> przedmioty(Long magazynId, String kategoria) {
        aktor.kadra();
        requireMagazyn(magazynId);
        if (kategoria == null || kategoria.isBlank()) {
            return jdbc.query("""
                    SELECT * FROM przedmiot_magazynowy
                     WHERE magazyn_id = ?
                     ORDER BY kategoria NULLS LAST, nazwa
                    """, przedmiotMapper, magazynId);
        }
        return jdbc.query("""
                SELECT * FROM przedmiot_magazynowy
                 WHERE magazyn_id = ? AND LOWER(kategoria) = LOWER(?)
                 ORDER BY nazwa
                """, przedmiotMapper, magazynId, kategoria.trim());
    }

    @Transactional(readOnly = true)
    public List<PrzedmiotMagazynowy> spisZNatury(Long magazynId) {
        return przedmioty(magazynId, null);
    }

    @Transactional(readOnly = true)
    public byte[] spisCsv(Long magazynId) {
        List<PrzedmiotMagazynowy> pozycje = spisZNatury(magazynId);
        StringBuilder csv = new StringBuilder();
        csv.append("Nazwa;Kategoria;Szacowana wartość;Miejsce;Dodano\r\n");
        for (PrzedmiotMagazynowy p : pozycje) {
            csv.append(csvPole(p.getNazwa())).append(';')
                    .append(csvPole(p.getKategoria())).append(';')
                    .append(csvPole(formatPieniedzy(p.getSzacowanaWartosc()))).append(';')
                    .append(csvPole(p.getOpisMiejsca())).append(';')
                    .append(csvPole(p.getUtworzono() == null ? "" : CSV_DATA.format(p.getUtworzono())))
                    .append("\r\n");
        }
        byte[] tresc = csv.toString().getBytes(StandardCharsets.UTF_8);
        byte[] bom = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] plik = new byte[bom.length + tresc.length];
        System.arraycopy(bom, 0, plik, 0, bom.length);
        System.arraycopy(tresc, 0, plik, bom.length, tresc.length);
        return plik;
    }

    @Transactional
    public PrzedmiotMagazynowy dodajPrzedmiot(Long magazynId, String nazwa, String kategoria,
                                              String opisMiejsca, BigDecimal szacowanaWartosc) {
        aktor.kadra();
        requireMagazyn(magazynId);
        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa przedmiotu jest wymagana.");
        }
        String kat = kanonicznaKategoria(kategoria);
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO przedmiot_magazynowy
                        (magazyn_id, nazwa, kategoria, opis_miejsca, szacowana_wartosc)
                    VALUES (?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, magazynId);
            ps.setString(2, nazwa.trim());
            ps.setString(3, kat);
            ps.setString(4, blank(opisMiejsca));
            if (szacowanaWartosc == null) ps.setNull(5, Types.NUMERIC);
            else ps.setBigDecimal(5, szacowanaWartosc);
            return ps;
        }, kh);
        return requirePrzedmiot(kh.getKey().longValue());
    }

    @Transactional
    public PrzedmiotMagazynowy aktualizujPrzedmiot(Long id, String nazwa, String kategoria,
                                                   String opisMiejsca, BigDecimal szacowanaWartosc, Long magazynId) {
        aktor.kadra();
        requirePrzedmiot(id);
        if (magazynId != null) requireMagazyn(magazynId);
        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa przedmiotu jest wymagana.");
        }
        String kat = kanonicznaKategoria(kategoria);
        jdbc.update("""
                UPDATE przedmiot_magazynowy
                   SET nazwa = ?, kategoria = ?, opis_miejsca = ?, szacowana_wartosc = ?,
                       magazyn_id = COALESCE(?, magazyn_id)
                 WHERE id = ?
                """, nazwa.trim(), kat, blank(opisMiejsca), szacowanaWartosc, magazynId, id);
        return requirePrzedmiot(id);
    }

    @Transactional
    public void usunPrzedmiot(Long id) {
        aktor.kadra();
        requirePrzedmiot(id);
        jdbc.update("DELETE FROM przedmiot_magazynowy WHERE id = ?", id);
    }

    private String kanonicznaKategoria(String kategoria) {
        String t = blank(kategoria);
        if (t == null) return null;
        List<String> istniejace = jdbc.query(
                "SELECT nazwa FROM magazyn_kategoria WHERE LOWER(nazwa) = LOWER(?)",
                (rs, n) -> rs.getString(1), t);
        if (!istniejace.isEmpty()) return istniejace.get(0);
        jdbc.update("INSERT INTO magazyn_kategoria (nazwa) VALUES (?)", t);
        return t;
    }

    private Magazyn requireMagazyn(Long id) {
        return jdbc.query(MAGAZYN_SQL + " WHERE m.id = ?", magazynMapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono magazynu."));
    }

    private PrzedmiotMagazynowy requirePrzedmiot(Long id) {
        return jdbc.query("SELECT * FROM przedmiot_magazynowy WHERE id = ?", przedmiotMapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono przedmiotu."));
    }

    private void istniejeUser(Long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono użytkownika.");
    }

    public static String wyswietl(String imie, String miano, String nazwisko, String username) {
        StringBuilder sb = new StringBuilder();
        for (String czesc : new String[]{imie, miano, nazwisko}) {
            if (czesc == null || czesc.isBlank()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(czesc.trim());
        }
        if (!sb.isEmpty()) return sb.toString();
        return username == null || username.isBlank() ? "" : username.trim();
    }

    private static String formatPieniedzy(BigDecimal v) {
        if (v == null) return "";
        return v.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    private static String csvPole(String v) {
        if (v == null) return "";
        boolean cytuj = v.indexOf(';') >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0;
        String t = v.replace("\"", "\"\"");
        return cytuj ? "\"" + t + "\"" : t;
    }

    private static LocalDateTime ldt(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }

    private static String blank(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}