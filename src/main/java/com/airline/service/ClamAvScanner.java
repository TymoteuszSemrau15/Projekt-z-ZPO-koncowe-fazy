package com.airline.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Klient protokołu clamd (ClamAV) komendą INSTREAM — bez dodatkowych zależności,
 * surowy socket TCP. Wyłączony domyślnie (zhr.clamav.enabled=false), bo wymaga
 * działającego demona clamd (np. kontener 'clamav/clamav' w docker-compose,port 3310).
 * Włączenie w application.properties:
 *   zhr.clamav.enabled=true
 *   zhr.clamav.host=localhost
 *   zhr.clamav.port=3310
 */
@Service
public class ClamAvScanner {

    private static final Logger log = LoggerFactory.getLogger(ClamAvScanner.class);
    private static final int CHUNK = 2048;
    private static final int TIMEOUT_MS = 5000;

    @Value("${zhr.clamav.enabled:false}")
    private boolean wlaczone;

    @Value("${zhr.clamav.host:localhost}")
    private String host;

    @Value("${zhr.clamav.port:3310}")
    private int port;

    /**
     * @return true jeśli plik jest czysty LUB skaner jest wyłączony/niedostępny
     *         (fail-open — żeby nieobecny ClamAV nie blokował całej aplikacji;
     *         w środowisku produkcyjnym rozważ fail-closed przez zmianę poniższego catch).
     */
    public boolean isClean(byte[] dane) {
        if (!wlaczone) {
            return true;
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);

            OutputStream out = socket.getOutputStream();
            DataInputStream in = new DataInputStream(socket.getInputStream());

            out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));

            int offset = 0;
            while (offset < dane.length) {
                int len = Math.min(CHUNK, dane.length - offset);
                writeSize(out, len);
                out.write(dane, offset, len);
                offset += len;
            }
            writeSize(out, 0); // zero-length chunk = koniec strumienia

            byte[] buf = new byte[4096];
            int n = in.read(buf);
            String odpowiedz = n > 0 ? new String(buf, 0, n, StandardCharsets.UTF_8) : "";

            boolean czysty = odpowiedz.contains("OK") && !odpowiedz.contains("FOUND");
            if (!czysty) {
                log.warn("ClamAV wykrył zagrożenie w przesłanym pliku: {}", odpowiedz.trim());
            }
            return czysty;

        } catch (IOException e) {
            log.warn("Skan ClamAV niedostępny ({}) — plik przepuszczony (fail-open). " +
                    "Sprawdź połączenie z clamd.", e.getMessage());
            return true;
        }
    }

    private static void writeSize(OutputStream out, int size) throws IOException {
        out.write(new byte[]{
                (byte) (size >>> 24), (byte) (size >>> 16), (byte) (size >>> 8), (byte) size
        });
    }
}