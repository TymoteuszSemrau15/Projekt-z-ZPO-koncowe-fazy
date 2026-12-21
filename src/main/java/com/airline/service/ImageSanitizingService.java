package com.airline.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

/**
 * Re-enkoduje przesłany obraz (dekodowanie do pikseli + zapis od nowa).
 * Niszczy wszelki "doczepiony" ładunek (polyglot files), metadane EXIF
 * z ewentualnym złośliwym payloadem, oraz exploity w parserach formatu
 * które mogłyby przetrwać samo kopiowanie bajtów.
 * Działa dla jpg/png/gif (wbudowane w JDK ImageIO).
 * WEBP: JDK nie ma natywnego dekodera — takie pliki NIE są re-enkodowane,
 * polegamy wtedy wyłącznie na walidacji magic bytes z PlikiStorage.
 * Jeśli chcesz pełne wsparcie WEBP, dodaj zależność
 * 'com.twelvemonkeys.imageio:imageio-webp' i obsłuż ją analogicznie.
 */
@Service
public class ImageSanitizingService {

    private static final Logger log = LoggerFactory.getLogger(ImageSanitizingService.class);

    /**
     * @param dane    oryginalne bajty pliku
     * @param rodzaj  rozszerzenie wykryte po magic bytes: jpg/png/gif/webp
     * @return         bezpieczne, re-enkodowane bajty, albo oryginalne dla webp
     * @throws IOException jeśli plik deklaruje się jako obraz, ale nie da się go zdekodować jako prawdziwy obraz
     */
    public byte[] sanitize(byte[] dane, String rodzaj) throws IOException {
        if ("webp".equals(rodzaj)) {
            log.debug("WEBP nie jest re-enkodowany (brak natywnego wsparcia JDK ImageIO).");
            return dane;
        }

        BufferedImage obraz;
        try (ByteArrayInputStream in = new ByteArrayInputStream(dane)) {
            obraz = ImageIO.read(in);
        }
        if (obraz == null) {
            throw new IOException("Plik deklaruje się jako obraz, ale nie udało się go odczytać jako prawidłowy obraz.");
        }

        String formatZapisu = switch (rodzaj) {
            case "png" -> "png";
            case "gif" -> "gif"; // uwaga: traci animację, zapisuje jedną klatkę
            default -> "jpg";
        };

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if ("jpg".equals(formatZapisu)) {
            zapiszJpegBezAlfa(obraz, out);
        } else {
            if (!ImageIO.write(obraz, formatZapisu, out)) {
                throw new IOException("Brak writera ImageIO dla formatu: " + formatZapisu);
            }
        }
        return out.toByteArray();
    }

    private void zapiszJpegBezAlfa(BufferedImage src, ByteArrayOutputStream out) throws IOException {
        BufferedImage bezAlfa = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        bezAlfa.createGraphics().drawImage(src, 0, 0, java.awt.Color.WHITE, null);

        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (!writers.hasNext()) {
            throw new IOException("Brak writera ImageIO dla JPG.");
        }
        ImageWriter writer = writers.next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(0.9f);
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            writer.write(null, new IIOImage(bezAlfa, null, null), param);
        } finally {
            writer.dispose();
        }
    }
}