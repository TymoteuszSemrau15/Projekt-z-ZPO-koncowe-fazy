package com.airline.service;

import com.airline.exception.HttpException;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class HtmlDoPdf {

    private static final Set<String> TAGI = Set.of(
            "p", "br", "b", "strong", "i", "em", "u", "s",
            "ul", "ol", "li", "h1", "h2", "h3", "h4",
            "blockquote", "table", "thead", "tbody",
            "tr", "th", "td", "img", "span", "div",
            "hr", "sub", "sup", "a", "font"
    );

    private static final Set<String> DOZWOLONE_STYLE_PROP = Set.of(
            "color", "background-color", "text-align",
            "font-weight", "font-style", "text-decoration", "font-size",
            // font-family celowo WYRZUCONE – edytor wstawia Arial/Times bez polskich glifów w PDF
            "page-break-before", "page-break-after", "page-break-inside",
            "margin", "margin-top", "margin-bottom", "margin-left", "margin-right",
            "padding", "width", "height", "max-width", "max-height", "float", "display"
    );

    private static final Pattern TAG = Pattern.compile(
            "</?([a-zA-Z0-9]+)([^>]*)>",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ATTR = Pattern.compile(
            "([a-zA-Z_:][-a-zA-Z0-9_:.]*)\\s*=\\s*(\"([^\"]*)\"|'([^']*)')"
    );

    private static final Pattern OBRAZ = Pattern.compile(
            "(?i)(<img\\b[^>]*\\bsrc\\s*=\\s*)(\"([^\"]*)\"|'([^']*)')"
    );

    private static final String PUSTY_PNG =
            "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO2l2YQAAAAASUVORK5CYII=";

    private final PlikiStorage pliki;

    public HtmlDoPdf(PlikiStorage pliki) {
        this.pliki = pliki;
    }

    /** PDF dokumentu – sama treść, bez nagłówka rozkazu. */
    public byte[] doPdfDokument(String tytul, String trescHtml) {
        String body = osadzObrazy(oczysc(trescHtml));
        String html = szablonDokumentu(tytul != null ? tytul : "Dokument", body);
        return renderuj(html);
    }

    /** Stare API – używane m.in. przez rozkazy pośrednio. */
    public byte[] doPdf(String tytul, String tresc) {
        return doPdfDokument(tytul, tresc);
    }

    public String htmlRozkazu(String numer, String bodyHtml, String jednostka,
                              String miejsceData, String podpis) {
        if (numer == null || numer.isBlank()) {
            numer = "—";
        }
        String oczyszczona = oczysc(bodyHtml);
        String zObrazami = osadzObrazy(oczyszczona);
        String logoBase64 = zaladujLogoBase64();
        return szablonRozkazu(numer, zObrazami, jednostka, miejsceData, podpis, logoBase64);
    }

    public byte[] doPdfRozkaz(String numer, String bodyHtml, String jednostka,
                              String miejsceData, String podpis) {
        return renderuj(htmlRozkazu(numer, bodyHtml, jednostka, miejsceData, podpis));
    }

    public byte[] renderuj(String html) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            zaladujFonty(builder);
            builder.useDefaultPageSize(210, 297, PdfRendererBuilder.PageSizeUnits.MM);
            builder.withHtmlContent(html, null);
            builder.toStream(baos);
            builder.run();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Błąd generowania PDF: {} | {}", e.getClass().getSimpleName(), e.getMessage(), e);
            throw new HttpException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Nie udało się wygenerować PDF: " + e.getMessage());
        }
    }

    /** Szablon DOKUMENTU – tylko treść (logo i tytuł są już w HTML edytora). */
    private String szablonDokumentu(String tytul, String body) {
        return """
                <!DOCTYPE html>
                <html lang="pl">
                <head>
                    <meta charset="UTF-8"/>
                    <title>__TYTUL__</title>
                    <style>
                        @page { size: A4; margin: 16mm 16mm 16mm 16mm; }
                        * { box-sizing: border-box; }
                        body {
                            font-family: 'DejaVuSans', sans-serif;
                            font-size: 11pt;
                            line-height: 1.45;
                            color: #111;
                            margin: 0;
                            padding: 0;
                        }
                        h1, h2, h3, h4 { margin: 12px 0 6px 0; page-break-after: avoid; }
                        p { margin: 5px 0; }
                        ul, ol { padding-left: 22px; margin: 5px 0; }
                        li { margin-bottom: 2px; }
                        table { border-collapse: collapse; width: 100%; }
                        td, th { border: 1px solid #ccc; padding: 4px 6px; vertical-align: top; }
                        img {
                            max-width: 42%;
                            max-height: 130px;
                            width: auto;
                            height: auto;
                        }
                        /* edytor czasem ustawia font inline – nadpisz na DejaVu */
                        span, div, p, li, td, th, h1, h2, h3, h4, b, i, u, strong, em {
                            font-family: 'DejaVuSans', sans-serif;
                        }
                    </style>
                </head>
                <body>
                __BODY__
                </body>
                </html>
                """
                .replace("__TYTUL__", tekstEsc(tytul))
                .replace("__BODY__", body == null ? "" : body);
    }

    /** Szablon ROZKAZU – z nagłówkiem (logo + jednostka). */
    private String szablonRozkazu(String numer, String body, String jednostka,
                                  String miejsceData, String podpis, String logoDataUri) {

        String logoImg = (logoDataUri == null || logoDataUri.isBlank())
                ? ""
                : "<img src=\"" + attr(logoDataUri) + "\" style=\"width:70px;height:auto;\" alt=\"Logo\"/>";

        return """
                <!DOCTYPE html>
                <html lang="pl">
                <head>
                    <meta charset="UTF-8"/>
                    <title>Rozkaz</title>
                    <style>
                        @page { size: A4; margin: 14mm 16mm 16mm 16mm; }
                        * { box-sizing: border-box; margin: 0; padding: 0; }
                        body {
                            font-family: 'DejaVuSans', sans-serif;
                            font-size: 11pt;
                            line-height: 1.4;
                            color: #111;
                        }
                        table.naglowek { width: 100%; border-collapse: collapse; margin-bottom: 6px; }
                        table.naglowek td { vertical-align: top; border: none; padding: 0; }
                        td.logo-cell { width: 80px; padding-right: 8px; }
                        td.data-cell { text-align: right; width: 30%; font-size: 10pt; }
                        .org-nazwa { font-weight: bold; margin-bottom: 2px; }
                        .org-linia { margin: 0; font-size: 10pt; }
                        hr.linia { border: none; border-top: 1.5px solid #222; margin: 8px 0 14px 0; }
                        .tytul-dok {
                            text-align: center;
                            font-size: 14pt;
                            font-weight: bold;
                            margin: 10px 0 16px 0;
                        }
                        h1, h2, h3, h4 { margin: 12px 0 6px 0; }
                        p { margin: 5px 0; }
                        ul, ol { padding-left: 22px; margin: 5px 0; }
                        img { max-width: 42%; max-height: 130px; height: auto; }
                        .podpis-blok { margin-top: 40px; text-align: right; }
                        .czuwaj { font-size: 13pt; font-weight: bold; margin-bottom: 3px; }
                    </style>
                </head>
                <body>
                    <table class="naglowek">
                        <tr>
                            <td class="logo-cell">__LOGO__</td>
                            <td>
                                <p class="org-nazwa">Związek Harcerstwa Rzeczypospolitej</p>
                                __JEDNOSTKA__
                            </td>
                            <td class="data-cell">__MIEJSCE__</td>
                        </tr>
                    </table>
                    <hr class="linia"/>
                    <div class="tytul-dok">__NUMER__</div>
                    __BODY__
                    <div class="podpis-blok">
                        <div class="czuwaj">Czuwaj!</div>
                        <div>__PODPIS__</div>
                    </div>
                </body>
                </html>
                """
                .replace("__NUMER__", tekstEsc(numer))
                .replace("__LOGO__", logoImg)
                .replace("__JEDNOSTKA__", formatujJednostke(jednostka))
                .replace("__MIEJSCE__", tekstEsc(miejsceData != null ? miejsceData : ""))
                .replace("__BODY__", body == null ? "" : body)
                .replace("__PODPIS__", tekstEsc(podpis != null ? podpis : ""));
    }

    private String formatujJednostke(String jednostka) {
        if (jednostka == null || jednostka.isBlank()) {
            return "";
        }
        String raw = jednostka
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replace("\r\n", "\n")
                .replace('\r', '\n');
        StringBuilder sb = new StringBuilder();
        for (String linia : raw.split("\n")) {
            String t = linia.trim();
            if (!t.isEmpty()) {
                sb.append("<p class=\"org-linia\">").append(tekstEsc(t)).append("</p>");
            }
        }
        return sb.toString();
    }

    private String zaladujLogoBase64() {
        String[] sciezki = {
                "/static/img/Nowe logo.png",
                "/img/Nowe logo.png",
                "/static/img/logo-bryg.png",
                "/img/logo-bryg.png",
                "/static/img/logo.png"
        };
        for (String sciezka : sciezki) {
            try (InputStream is = getClass().getResourceAsStream(sciezka)) {
                if (is != null) {
                    return "data:image/png;base64," + Base64.getEncoder().encodeToString(is.readAllBytes());
                }
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    public String oczysc(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }

        html = html
                .replace("&amp;nbsp;", " ")
                .replace("&amp;amp;", "&amp;")
                .replace("&nbsp;", "&#160;")
                .replace("&NBSP;", "&#160;")
                .replace('\u00a0', ' ')
                .replace("&ensp;", "&#8194;")
                .replace("&emsp;", "&#8195;")
                .replace("&thinsp;", "&#8201;")
                .replace("&ndash;", "&#8211;")
                .replace("&mdash;", "&#8212;")
                .replace("&bull;", "&#8226;")
                .replace("&middot;", "&#183;")
                .replace("&hellip;", "&#8230;")
                .replace("&laquo;", "&#171;")
                .replace("&raquo;", "&#187;");

        // wyrzuć font-family z inline style (Arial/Times psują polskie znaki w PDF)
        html = html.replaceAll("(?i)font-family\\s*:\\s*[^;\"']+;?", "");

        html = html
                .replaceAll("(?is)<span[^>]*class=\"[^\"]*doc-img-toolbar[^\"]*\"[^>]*>.*?</span>", "")
                .replaceAll("(?is)<span[^>]*class=\"[^\"]*doc-img-handle[^\"]*\"[^>]*>.*?</span>", "")
                .replaceAll("[⬅➡↔←→⇄⇅⇤⇥▢□✕×✖]", "");

        html = html.replaceAll("(?is)<span[^>]*class=\"[^\"]*doc-img-wrap[^\"]*\"[^>]*>", "");

        // face= na <font> też wyrzuć przy tagOpen – przez whitelist atrybutów

        StringBuilder out = new StringBuilder();
        Deque<String> stos = new ArrayDeque<>();
        Matcher m = TAG.matcher(html);
        int last = 0;

        while (m.find()) {
            out.append(tekstMiedzyTagami(html.substring(last, m.start())));

            String raw = m.group(0);
            String nazwa = m.group(1).toLowerCase(Locale.ROOT);
            String attrs = m.group(2) == null ? "" : m.group(2);
            boolean zamkniecie = raw.startsWith("</");
            boolean self = raw.endsWith("/>")
                    || nazwa.equals("br") || nazwa.equals("hr") || nazwa.equals("img");

            if (!TAGI.contains(nazwa)) {
                last = m.end();
                continue;
            }

            if (zamkniecie) {
                while (!stos.isEmpty()) {
                    String top = stos.pop();
                    out.append("</").append(top).append(">");
                    if (top.equals(nazwa)) {
                        break;
                    }
                }
            } else if (self) {
                out.append(tagSelf(nazwa, attrs));
            } else {
                if (nazwa.equals("p") || nazwa.equals("h1") || nazwa.equals("h2")
                        || nazwa.equals("h3") || nazwa.equals("h4")) {
                    while (!stos.isEmpty()
                            && (stos.peek().equals("p") || stos.peek().startsWith("h"))) {
                        out.append("</").append(stos.pop()).append(">");
                    }
                }
                out.append(tagOpen(nazwa, attrs));
                stos.push(nazwa);
            }

            last = m.end();
        }
        out.append(tekstMiedzyTagami(html.substring(last)));

        while (!stos.isEmpty()) {
            out.append("</").append(stos.pop()).append(">");
        }

        return out.toString()
                .replace("&nbsp;", "&#160;")
                .replace("&NBSP;", "&#160;");
    }

    private String osadzObrazy(String html) {
        if (html == null) {
            return "";
        }
        Matcher m = OBRAZ.matcher(html);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String prefix = m.group(1);
            String src = m.group(3) != null ? m.group(3) : m.group(4);
            String dataUri = zrodloDoDataUri(src);
            m.appendReplacement(sb, Matcher.quoteReplacement(prefix + "\"" + dataUri + "\""));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private String zrodloDoDataUri(String src) {
        if (src == null || src.isBlank()) {
            return PUSTY_PNG;
        }
        if (src.startsWith("data:")) {
            return src;
        }
        try {
            String path = src.trim();
            if (path.startsWith("/api/pliki/")) {
                path = path.substring("/api".length());
            }
            if (path.startsWith("/pliki/") || path.startsWith("pliki/")) {
                String id = path.replaceFirst("^/?pliki/", "").split("[/?#]")[0];
                Path p = pliki.sciezka(id);
                if (p != null && Files.exists(p)) {
                    byte[] bytes = Files.readAllBytes(p);
                    String mime = Files.probeContentType(p);
                    if (mime == null) {
                        mime = "image/png";
                    }
                    return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(bytes);
                }
            }
        } catch (Exception e) {
            log.warn("Nie udało się osadzić obrazu {}: {}", src, e.getMessage());
        }
        return PUSTY_PNG;
    }

    private void zaladujFonty(PdfRendererBuilder builder) {
        rejestrujFont(builder, "/fonts/DejaVuSans.ttf", "DejaVuSans", 400);
        rejestrujFont(builder, "/fonts/DejaVuSans-Bold.ttf", "DejaVuSans", 700);
        Path dir = Path.of("src/main/resources/fonts");
        if (Files.isDirectory(dir)) {
            rejestrujFontPlik(builder, dir.resolve("DejaVuSans.ttf"), "DejaVuSans", 400);
            rejestrujFontPlik(builder, dir.resolve("DejaVuSans-Bold.ttf"), "DejaVuSans", 700);
        }
    }

    private void rejestrujFont(PdfRendererBuilder builder, String classpath, String family, int weight) {
        try (InputStream in = getClass().getResourceAsStream(classpath)) {
            if (in == null) {
                log.debug("Brak fontu na classpath: {}", classpath);
                return;
            }
            Path tmp = Files.createTempFile("zhr-font-", ".ttf");
            tmp.toFile().deleteOnExit();
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            builder.useFont(tmp.toFile(), family, weight, FontStyle.NORMAL, true);
            log.info("Font {} waga {} z {}", family, weight, classpath);
        } catch (Exception e) {
            log.warn("Font {}: {}", classpath, e.getMessage());
        }
    }

    private void rejestrujFontPlik(PdfRendererBuilder builder, Path file, String family, int weight) {
        try {
            if (Files.isRegularFile(file)) {
                builder.useFont(file.toFile(), family, weight, FontStyle.NORMAL, true);
            }
        } catch (Exception ignored) {
        }
    }

    private static String tagSelf(String nazwa, String atrybuty) {
        if (nazwa.equals("br") || nazwa.equals("hr")) {
            return "<" + nazwa + "/>";
        }
        if (nazwa.equals("img")) {
            String src = atrybut(atrybuty, "src");
            String alt = atrybut(atrybuty, "alt");
            String style = oczyscStyle(atrybut(atrybuty, "style"));
            if (style.isBlank()) {
                style = "max-width:42%;max-height:130px;height:auto;";
            } else {
                if (!style.contains("max-width")) {
                    style += "max-width:42%;";
                }
                if (!style.contains("max-height")) {
                    style += "max-height:130px;";
                }
            }
            return "<img src=\"" + attr(src) + "\" alt=\"" + attr(alt)
                    + "\" style=\"" + attr(style) + "\"/>";
        }
        return "<" + nazwa + "/>";
    }

    private static String tagOpen(String nazwa, String atrybuty) {
        if (nazwa.equals("a")) {
            String href = atrybut(atrybuty, "href");
            String style = oczyscStyle(atrybut(atrybuty, "style"));
            String styleAttr = style.isEmpty() ? "" : " style=\"" + attr(style) + "\"";
            return "<a href=\"" + attr(href) + "\"" + styleAttr + ">";
        }
        String style = oczyscStyle(atrybut(atrybuty, "style"));
        String styleAttr = style.isEmpty() ? "" : " style=\"" + attr(style) + "\"";
        if (nazwa.equals("td") || nazwa.equals("th")) {
            return "<" + nazwa + styleAttr + liczba(atrybuty, "colspan") + liczba(atrybuty, "rowspan") + ">";
        }
        return "<" + nazwa + styleAttr + ">";
    }

    private static String oczyscStyle(String style) {
        if (style == null || style.isBlank()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String part : style.split(";")) {
            String[] kv = part.split(":", 2);
            if (kv.length != 2) {
                continue;
            }
            String prop = kv[0].trim().toLowerCase(Locale.ROOT);
            String val = kv[1].trim();
            String lower = val.toLowerCase(Locale.ROOT);
            if (DOZWOLONE_STYLE_PROP.contains(prop)
                    && !lower.contains("url(")
                    && !lower.contains("expression")
                    && !lower.contains("javascript:")) {
                out.append(prop).append(':').append(val).append(';');
            }
        }
        return out.toString();
    }

    private static String liczba(String attrs, String name) {
        String v = atrybut(attrs, name);
        if (v == null || !v.matches("\\d{1,2}")) {
            return "";
        }
        return " " + name + "=\"" + v + "\"";
    }

    private static String atrybut(String attrs, String name) {
        if (attrs == null) {
            return "";
        }
        Matcher m = ATTR.matcher(attrs);
        while (m.find()) {
            if (m.group(1).equalsIgnoreCase(name)) {
                return m.group(3) != null ? m.group(3) : (m.group(4) != null ? m.group(4) : "");
            }
        }
        return "";
    }

    private static String tekstMiedzyTagami(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        return s.replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String tekstEsc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String attr(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;");
    }
}