package com.airline.service;

import com.airline.exception.HttpException;
import com.airline.model.ProbaNaStopien;
import com.airline.model.Rozkaz;
import com.airline.model.RozkazKategoria;
import com.airline.model.Sprawnosc;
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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class RozkazService {

    private static final DateTimeFormatter DATA =
            DateTimeFormatter.ofPattern("d MMMM yyyy", new Locale("pl", "PL"));

    private final JdbcTemplate jdbc;
    private final AktualnyUzytkownik aktor;
    private final HtmlDoPdf htmlDoPdf;

    public record RozkazSzczegoly(
            Rozkaz rozkaz,
            List<RozkazKategoria> kategorie,
            List<Sprawnosc> sprawnosci,
            List<ProbaNaStopien> ukonczoneProby
    ) {}

    private final RowMapper<Rozkaz> rozkazMapper = (rs, n) -> Rozkaz.builder()
            .id(rs.getLong("id"))
            .tworcaId(rs.getObject("tworca_id", Long.class))
            .tworcaUsername(rs.getString("username"))
            .dataUtworzenia(localDate(rs.getDate("data_utworzenia")))
            .jednostka(rs.getString("jednostka"))
            .numerRozkazu(rs.getString("numer_rozkazu"))
            .miejsce(rs.getString("miejsce"))
            .preambula(rs.getString("preambula"))
            .podpisInstruktora(rs.getString("podpis_instruktora"))
            .utworzono(ldt(rs.getTimestamp("utworzono")))
            .build();

    private final RowMapper<RozkazKategoria> kategoriaMapper = (rs, n) -> RozkazKategoria.builder()
            .id(rs.getLong("id"))
            .rozkazId(rs.getLong("rozkaz_id"))
            .nazwa(rs.getString("nazwa"))
            .tresc(rs.getString("tresc"))
            .kolejnosc(rs.getInt("kolejnosc"))
            .build();

    private static final String ROZKAZ_SQL = """
            SELECT r.*, u.username
              FROM rozkaz r
              LEFT JOIN app_user u ON u.id = r.tworca_id
            """;

    @Transactional(readOnly = true)
    public List<Rozkaz> archiwum() {
        aktor.kadra();
        return jdbc.query(ROZKAZ_SQL + " ORDER BY r.data_utworzenia DESC NULLS LAST, r.id DESC", rozkazMapper);
    }

    @Transactional(readOnly = true)
    public RozkazSzczegoly get(Long id) {
        aktor.kadra();
        Rozkaz r = require(id);
        return new RozkazSzczegoly(r, kategorie(id), sprawnosci(id), proby(id));
    }

    public byte[] generatePdf(Long id) {
        return htmlDoPdf.renderuj(htmlPodgladu(id));
    }

    @Transactional(readOnly = true)
    public String htmlPodgladu(Long id) {
        RozkazSzczegoly s = get(id);
        Rozkaz r = s.rozkaz();

        String numer = r.getNumerRozkazu() == null || r.getNumerRozkazu().isBlank()
                ? "L. " + r.getId()
                : r.getNumerRozkazu();

        StringBuilder body = new StringBuilder();

        if (r.getPreambula() != null && !r.getPreambula().isBlank()) {
            body.append(htmlDoPdf.oczysc(r.getPreambula()));
        }

        for (RozkazKategoria k : s.kategorie()) {
            body.append("<h2>").append(htmlDoPdf.oczysc(k.getNazwa())).append("</h2>");
            if (k.getTresc() != null && !k.getTresc().isBlank()) {
                body.append(htmlDoPdf.oczysc(k.getTresc()));
            }
        }

        if (!s.sprawnosci().isEmpty()) {
            body.append("<h2>Przyznane sprawności</h2><ul>");
            for (Sprawnosc sp : s.sprawnosci()) {
                body.append("<li>").append(htmlDoPdf.oczysc(sp.getNazwa()));
                if (sp.getLiczbaGwiazdek() > 0) {
                    body.append(" (").append(sp.getLiczbaGwiazdek()).append("*)");
                }
                if (sp.getDzial() != null && !sp.getDzial().isBlank()) {
                    body.append(" — ").append(htmlDoPdf.oczysc(sp.getDzial()));
                }
                body.append("</li>");
            }
            body.append("</ul>");
        }

        if (!s.ukonczoneProby().isEmpty()) {
            body.append("<h2>Ukończone próby</h2><ul>");
            for (ProbaNaStopien p : s.ukonczoneProby()) {
                body.append("<li>")
                        .append(htmlDoPdf.oczysc(p.getHarcerzUsername()))
                        .append(" — ")
                        .append(htmlDoPdf.oczysc(p.getStopien()))
                        .append("</li>");
            }
            body.append("</ul>");
        }

        String miejsceData = miejsceIData(r);
        String jednostka = r.getJednostka() != null && !r.getJednostka().isBlank()
                ? r.getJednostka()
                : "34 Bydgoska Wodna Drużyna Harcerzy „Bryg”";

        return htmlDoPdf.htmlRozkazu(
                numer,
                body.toString(),
                jednostka,
                miejsceData,
                r.getPodpisInstruktora()
        );
    }

    @Transactional
    public Rozkaz utworz(String numer, String jednostka, String miejsce, String preambula, String podpis, LocalDate data) {
        aktor.kadra();
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO rozkaz (tworca_id, data_utworzenia, jednostka, numer_rozkazu, miejsce, preambula, podpis_instruktora)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, aktor.wymagaj().getId());
            ps.setDate(2, Date.valueOf(data != null ? data : LocalDate.now()));
            ps.setString(3, blank(jednostka));
            ps.setString(4, blank(numer));
            ps.setString(5, blank(miejsce));
            ps.setString(6, html(preambula));
            ps.setString(7, blank(podpis));
            return ps;
        }, kh);
        return require(kh.getKey().longValue());
    }

    @Transactional
    public Rozkaz aktualizuj(Long id, String numer, String jednostka, String miejsce,
                             String preambula, String podpis, LocalDate data) {
        aktor.kadra();
        require(id);
        jdbc.update("""
                UPDATE rozkaz
                   SET numer_rozkazu = ?, jednostka = ?, miejsce = ?, preambula = ?,
                       podpis_instruktora = ?, data_utworzenia = COALESCE(CAST(? AS date), data_utworzenia)
                 WHERE id = ?
                """, blank(numer), blank(jednostka), blank(miejsce), html(preambula), blank(podpis),
                data == null ? null : Date.valueOf(data), id);
        return require(id);
    }

    @Transactional
    public RozkazKategoria dodajKategorie(Long rozkazId, String nazwa, String tresc, int kolejnosc) {
        aktor.kadra();
        require(rozkazId);
        if (nazwa == null || nazwa.isBlank()) {
            throw new HttpException(HttpStatus.BAD_REQUEST, "Nazwa kategorii rozkazu jest wymagana.");
        }
        var kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO rozkaz_kategoria (rozkaz_id, nazwa, tresc, kolejnosc)
                    VALUES (?, ?, ?, ?)
                    """, new String[]{"id"});
            ps.setLong(1, rozkazId);
            ps.setString(2, nazwa.trim());
            ps.setString(3, html(tresc));
            ps.setInt(4, kolejnosc);
            return ps;
        }, kh);
        long id = kh.getKey().longValue();
        return jdbc.query("SELECT * FROM rozkaz_kategoria WHERE id = ?", kategoriaMapper, id).get(0);
    }

    @Transactional
    public void usunKategorie(Long kategoriaId) {
        aktor.kadra();
        jdbc.update("DELETE FROM rozkaz_kategoria WHERE id = ?", kategoriaId);
    }

    @Transactional
    public void powiazSprawnosc(Long rozkazId, Long sprawnoscId) {
        aktor.kadra();
        require(rozkazId);
        istnieje("sprawnosc", sprawnoscId, "Nie znaleziono sprawności.");
        jdbc.update("""
                INSERT INTO rozkaz_sprawnosc (rozkaz_id, sprawnosc_id) VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, rozkazId, sprawnoscId);
    }

    @Transactional
    public void powiazProbe(Long rozkazId, Long probaId) {
        aktor.kadra();
        require(rozkazId);
        istnieje("proba_na_stopien", probaId, "Nie znaleziono próby.");
        jdbc.update("""
                INSERT INTO rozkaz_ukonczona_proba (rozkaz_id, proba_id) VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, rozkazId, probaId);
    }

    @Transactional
    public void usun(Long id) {
        aktor.kadra();
        require(id);
        jdbc.update("DELETE FROM rozkaz WHERE id = ?", id);
    }

    private String miejsceIData(Rozkaz r) {
        String miejsce = r.getMiejsce() == null ? "" : r.getMiejsce().trim();
        String data = r.getDataUtworzenia() == null ? "" : r.getDataUtworzenia().format(DATA);
        if (miejsce.isBlank() && data.isBlank()) return "";
        if (miejsce.isBlank()) return data + " roku";
        if (data.isBlank()) return miejsce;
        return miejsce + ", " + data + " roku";
    }

    private List<RozkazKategoria> kategorie(Long rozkazId) {
        return jdbc.query("""
                SELECT * FROM rozkaz_kategoria WHERE rozkaz_id = ? ORDER BY kolejnosc, id
                """, kategoriaMapper, rozkazId);
    }

    private List<Sprawnosc> sprawnosci(Long rozkazId) {
        return jdbc.query("""
                SELECT s.* FROM sprawnosc s
                  JOIN rozkaz_sprawnosc rs ON rs.sprawnosc_id = s.id
                 WHERE rs.rozkaz_id = ?
                 ORDER BY s.nazwa
                """, (rs, n) -> Sprawnosc.builder()
                .id(rs.getLong("id"))
                .liczbaGwiazdek(rs.getInt("liczba_gwiazdek"))
                .nazwa(rs.getString("nazwa"))
                .dzial(rs.getString("dzial"))
                .wzorDoWyszycia(rs.getString("wzor_do_wyszycia"))
                .zadaniaDoZrealizowania(rs.getString("zadania_do_zrealizowania"))
                .build(), rozkazId);
    }

    private List<ProbaNaStopien> proby(Long rozkazId) {
        return jdbc.query("""
                SELECT p.*, h.username AS harcerz_username, o.username AS opiekun_username
                  FROM proba_na_stopien p
                  JOIN rozkaz_ukonczona_proba rp ON rp.proba_id = p.id
                  JOIN app_user h ON h.id = p.harcerz_id
                  LEFT JOIN app_user o ON o.id = p.opiekun_id
                 WHERE rp.rozkaz_id = ?
                """, (rs, n) -> ProbaNaStopien.builder()
                .id(rs.getLong("id"))
                .harcerzId(rs.getLong("harcerz_id"))
                .harcerzUsername(rs.getString("harcerz_username"))
                .opiekunId(rs.getObject("opiekun_id", Long.class))
                .opiekunUsername(rs.getString("opiekun_username"))
                .stopien(rs.getString("stopien"))
                .ukonczona(rs.getBoolean("ukonczona"))
                .build(), rozkazId);
    }

    private Rozkaz require(Long id) {
        return jdbc.query(ROZKAZ_SQL + " WHERE r.id = ?", rozkazMapper, id).stream().findFirst()
                .orElseThrow(() -> new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono rozkazu."));
    }

    private void istnieje(String tabela, Long id, String komunikat) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela + " WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) throw new HttpException(HttpStatus.NOT_FOUND, komunikat);
    }

    private static LocalDate localDate(Date d) {
        return d == null ? null : d.toLocalDate();
    }

    private static LocalDateTime ldt(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v;
    }

    private String html(String v) {
        if (v == null || v.isBlank()) return null;
        String c = htmlDoPdf.oczysc(v);
        return c.isBlank() ? null : c;
    }
}