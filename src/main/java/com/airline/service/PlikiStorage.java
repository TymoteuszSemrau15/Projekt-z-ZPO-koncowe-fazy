package com.airline.service;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class PlikiStorage {

    public static final long MAX_BAJTOW = 8L * 1024 * 1024;
    private static final Set<String> DOZWOLONE = Set.of("jpg", "png", "gif", "webp");

    @PostConstruct
    void init() throws IOException {
        Files.createDirectories(katalog());
    }

    public Path katalog() {
        return Paths.get(System.getProperty("user.dir"), "uploads").toAbsolutePath().normalize();
    }

    public boolean dopuszczalnaNazwa(String nazwa) {
        if (nazwa == null) return false;
        int kropka = nazwa.lastIndexOf('.');
        if (kropka < 1) return false;
        String ext = nazwa.substring(kropka + 1).toLowerCase(Locale.ROOT);
        String rdzen = nazwa.substring(0, kropka);
        return DOZWOLONE.contains(ext) && rdzen.matches("[a-f0-9]{32}");
    }

    public boolean istnieje(String nazwa) {
        if (!dopuszczalnaNazwa(nazwa)) return false;
        Path plik = katalog().resolve(nazwa).normalize();
        return plik.startsWith(katalog()) && Files.isRegularFile(plik);
    }

    public Path sciezka(String nazwa) {
        if (!istnieje(nazwa)) return null;
        return katalog().resolve(nazwa).normalize();
    }

    public String contentType(String nazwa) {
        String ext = nazwa.substring(nazwa.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return switch (ext) {
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            default -> "image/jpeg";
        };
    }

    private final ImageSanitizingService imageSanitizingService;
    private final ClamAvScanner clamAvScanner;

    public PlikiStorage(
            ImageSanitizingService imageSanitizingService,
            ClamAvScanner clamAvScanner
    ) {
        this.imageSanitizingService = imageSanitizingService;
        this.clamAvScanner = clamAvScanner;
    }

    public String zapisz(MultipartFile plik) throws IOException {
        if (plik == null || plik.isEmpty()) {
            throw new IOException("Pusty plik.");
        }
        if (plik.getSize() > MAX_BAJTOW) {
            throw new IOException("Plik jest za duży.");
        }

        byte[] oryginal = plik.getBytes();
        String rodzaj = wykryj(java.util.Arrays.copyOf(oryginal, Math.min(16, oryginal.length)));
        if (rodzaj == null) {
            throw new IOException("Dozwolone są tylko JPG, PNG, GIF i WEBP.");
        }
        if (!clamAvScanner.isClean(oryginal)) {
            throw new IOException("Plik odrzucony przez skaner antywirusowy.");
        }

        byte[] bezpieczne = imageSanitizingService.sanitize(oryginal, rodzaj);
        if (bezpieczne == null || bezpieczne.length == 0) {
            throw new IOException("Nie udało się przetworzyć pliku graficznego.");
        }

        String nazwa = UUID.randomUUID().toString().replace("-", "") + "." + rodzaj;
        Path katalogDocelowy = katalog().toAbsolutePath().normalize();
        Path cel = katalogDocelowy.resolve(nazwa).normalize();
        if (!cel.startsWith(katalogDocelowy)) {
            throw new IOException("Zła ścieżka.");
        }

        Files.createDirectories(katalogDocelowy);
        Files.write(cel, bezpieczne, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        return nazwa;
    }


    public byte[] wczytaj(String nazwa) throws IOException {
        Path plik = sciezka(nazwa);
        if (plik == null) {
            return null;
        }
        return Files.readAllBytes(plik);
    }

    private static String wykryj(byte[] h) {
        if (h == null || h.length < 3) return null;
        if ((h[0] & 0xff) == 0xFF && (h[1] & 0xff) == 0xD8 && (h[2] & 0xff) == 0xFF) return "jpg";
        if (h.length >= 8
                && (h[0] & 0xff) == 0x89 && h[1] == 0x50 && h[2] == 0x4E && h[3] == 0x47
                && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A) return "png";
        if (h.length >= 6 && h[0] == 'G' && h[1] == 'I' && h[2] == 'F' && h[3] == '8') return "gif";
        if (h.length >= 12
                && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') return "webp";
        return null;
    }
}