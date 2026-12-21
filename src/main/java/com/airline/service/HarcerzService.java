package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.AppUser;
import com.airline.model.HarcerzWidok;
import com.airline.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Karta harcerza: wyszukiwanie, zastęp, stopień, funkcja, telefony, rodzic, składki.
 * UserService zostaje przy koncie (login, rola, hasło).
 */
@Service
@RequiredArgsConstructor
public class HarcerzService {

    private final JdbcTemplate jdbc;
    private final AppUserRepository users;
    private final AktualnyUzytkownik aktor;
    private final CharakterystykaHarcerzaService charakterystyki;
    private final ZgodaCzlonkowskaService zgody;
    private final HistoriaPrzynaleznosciService historia;

    @Transactional(readOnly = true)
    public List<HarcerzWidok> szukaj(String q, Long zastepId) {
        aktor.kadra();
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (zastepId != null) {
            sql.append(" AND u.zastep_id = ?");
            args.add(zastepId);
        }
        if (q != null && !q.isBlank()) {
            sql.append("""
                     AND LOWER(CONCAT_WS(' ', COALESCE(u.imie,''), COALESCE(u.miano,''),
                                          COALESCE(u.nazwisko,''), u.username,
                                          COALESCE(u.telefon,''), COALESCE(u.telefon_awaryjny,''))) LIKE ?
                    """);
            args.add("%" + q.trim().toLowerCase() + "%");
        }
        sql.append(" ORDER BY u.nazwisko NULLS LAST, u.imie NULLS LAST, u.username");
        return jdbc.query(sql.toString(), (rs, n) -> widokBezSzczegolow(rs), args.toArray());
    }

    @Transactional(readOnly = true)
    public List<HarcerzWidok> czlonkowieZastepu(Long zastepId) {
        aktor.kadraLubZastepowy();
        return jdbc.query(SELECT + " WHERE u.zastep_id = ? ORDER BY u.nazwisko NULLS LAST, u.username",
                (rs, n) -> widokBezSzczegolow(rs), zastepId);
    }

    @Transactional(readOnly = true)
    public HarcerzWidok szczegoly(Long id) {
        AppUser ja = aktor.wymagaj();
        Wiersz w = wiersz(id);
        if (!aktor.kadraZalogowana()
                && !ja.getId().equals(id)
                && (w.rodzicId() == null || !w.rodzicId().equals(ja.getId()))) {
            throw new HttpException(HttpStatus.FORBIDDEN, "Nie masz wglądu w tę kartę.");
        }
        return HarcerzWidok.of(w.user(), charakterystyki.dlaHarcerza(id).orElse(null), zgody.lista(id));
    }

    @Transactional
    public HarcerzWidok aktualizuj(Long id,
                                   String imie, String miano, String nazwisko,
                                   String stopien, String funkcjaWDruzynie,
                                   String telefon, String telefonAwaryjny,
                                   Long rodzicId, Long przelozonyId, Long zastepId,
                                   Boolean oplaconeSkladki) {
        aktor.kadra();
        Wiersz przed = wiersz(id);

        if (id.equals(rodzicId) || id.equals(przelozonyId)) {
            throw new HttpException(HttpStatus.BAD_REQUEST,
                    "Harcerz nie może być swoim rodzicem ani przełożonym.");
        }
        if (rodzicId != null) {
            istnieje(rodzicId, "Nie znaleziono konta rodzica.");
        }
        if (przelozonyId != null) {
            istnieje(przelozonyId, "Nie znaleziono przełożonego.");
        }
        if (zastepId != null) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM zastep WHERE id = ?", Integer.class, zastepId);
            if (n == null || n == 0) {
                throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono zastępu.");
            }
        }

        jdbc.update("""
                UPDATE app_user
                   SET imie = ?, miano = ?, nazwisko = ?, stopien = ?, funkcja_w_druzynie = ?,
                       telefon = ?, telefon_awaryjny = ?,
                       rodzic_id = ?, przelozony_id = ?, zastep_id = ?,
                       oplacone_skladki = ?, updated_at = now()
                 WHERE id = ?
                """,
                blank(imie), blank(miano), blank(nazwisko), blank(stopien), blank(funkcjaWDruzynie),
                blank(telefon), blank(telefonAwaryjny),
                rodzicId, przelozonyId, zastepId,
                oplaconeSkladki != null ? oplaconeSkladki : przed.user().isOplaconeSkladki(),
                id);

        if (!eq(przed.user().getStopien(), blank(stopien))) {
            historia.zapisz(id, "ZMIANA_STOPNIA",
                    "Stopień: " + opis(przed.user().getStopien()) + " → " + opis(blank(stopien)), null);
        }
        if (!eq(przed.user().getFunkcjaWDruzynie(), blank(funkcjaWDruzynie))) {
            historia.zapisz(id, "ZMIANA_FUNKCJI",
                    "Funkcja: " + opis(przed.user().getFunkcjaWDruzynie()) + " → " + opis(blank(funkcjaWDruzynie)), null);
        }
        if (!eq(przed.user().getZastepId(), zastepId)) {
            historia.zapisz(id, "ZMIANA_ZASTEPU",
                    "Zastęp: " + opisZastepu(przed.user().getZastepId()) + " → " + opisZastepu(zastepId), null);
        }

        return szczegoly(id);
    }

    @Transactional
    public void odejscie(Long id, String opis) {
        aktor.kadra();
        AppUser u = users.findById(id).orElseThrow(() ->
                new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono użytkownika."));
        if ("ADMIN".equals(u.getRole())) {
            throw new HttpException(HttpStatus.FORBIDDEN, "Nie wyłącza się konta administratora z karty harcerza.");
        }
        users.setEnabled(id, false);
        historia.zapisz(id, "ODEJSCIE", blank(opis), null);
    }

    @Transactional
    public void powrot(Long id, String opis) {
        aktor.kadra();
        wiersz(id);
        users.setEnabled(id, true);
        historia.zapisz(id, "POWROT", blank(opis), null);
    }

    private static final String SELECT = """
            SELECT u.id, u.username, u.imie, u.miano, u.nazwisko, u.stopien, u.funkcja_w_druzynie,
                   u.telefon, u.telefon_awaryjny,
                   u.zastep_id, z.nazwa AS zastep_nazwa, u.rodzic_id, u.przelozony_id,
                   u.oplacone_skladki, u.created_at
              FROM app_user u
              LEFT JOIN zastep z ON z.id = u.zastep_id
            """;

    private Wiersz wiersz(Long id) {
        List<Wiersz> list = jdbc.query(SELECT + " WHERE u.id = ?", (rs, n) -> {
            AppUser u = mapUser(rs);
            return new Wiersz(u, u.getRodzicId());
        }, id);
        if (list.isEmpty()) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono harcerza.");
        }
        return list.get(0);
    }

    private HarcerzWidok widokBezSzczegolow(java.sql.ResultSet rs) throws java.sql.SQLException {
        return HarcerzWidok.of(mapUser(rs), null, List.of());
    }

    private AppUser mapUser(java.sql.ResultSet rs) throws java.sql.SQLException {
        var created = rs.getTimestamp("created_at");
        return AppUser.builder()
                .id(rs.getLong("id"))
                .username(rs.getString("username"))
                .imie(rs.getString("imie"))
                .miano(rs.getString("miano"))
                .nazwisko(rs.getString("nazwisko"))
                .stopien(rs.getString("stopien"))
                .funkcjaWDruzynie(rs.getString("funkcja_w_druzynie"))
                .telefon(rs.getString("telefon"))
                .telefonAwaryjny(rs.getString("telefon_awaryjny"))
                .zastepId(rs.getObject("zastep_id", Long.class))
                .zastepNazwa(rs.getString("zastep_nazwa"))
                .rodzicId(rs.getObject("rodzic_id", Long.class))
                .przelozonyId(rs.getObject("przelozony_id", Long.class))
                .oplaconeSkladki(rs.getBoolean("oplacone_skladki"))
                .createdAt(created == null ? null : created.toInstant().atOffset(ZoneOffset.UTC))
                .build();
    }

    private void istnieje(Long id, String komunikat) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) {
            throw new HttpException(HttpStatus.NOT_FOUND, komunikat);
        }
    }

    private String opisZastepu(Long id) {
        if (id == null) return "brak";
        List<String> nazwy = jdbc.query("SELECT nazwa FROM zastep WHERE id = ?",
                (rs, n) -> rs.getString(1), id);
        return nazwy.isEmpty() ? ("#" + id) : nazwy.get(0);
    }

    private static boolean eq(Object a, Object b) {
        return a == null ? b == null : a.equals(b);
    }

    private static String opis(String v) {
        return v == null || v.isBlank() ? "brak" : v;
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private record Wiersz(AppUser user, Long rodzicId) {}
}