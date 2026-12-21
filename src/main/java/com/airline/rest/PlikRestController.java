package com.airline.rest;

import com.airline.exception.HttpException;
import com.airline.service.PlikiStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/pliki")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','DRUZYNOWY','KADROWICZ')")
public class PlikRestController {

    private final PlikiStorage storage;

    @PostMapping
    public Map<String, String> wgraj(@RequestParam("plik") MultipartFile plik) {
        try {
            String nazwa = storage.zapisz(plik);
            return Map.of("plik", nazwa);
        } catch (IOException e) {
            String msg = e.getMessage() == null ? "Nie udało się zapisać zdjęcia." : e.getMessage();
            HttpStatus status = msg.contains("duży") ? HttpStatus.PAYLOAD_TOO_LARGE : HttpStatus.BAD_REQUEST;
            throw new HttpException(status, msg);
        }
    }

    @GetMapping("/{nazwa}")
    public ResponseEntity<FileSystemResource> pobierz(@PathVariable String nazwa) {
        var sciezka = storage.sciezka(nazwa);
        if (sciezka == null) {
            throw new HttpException(HttpStatus.NOT_FOUND, "Nie znaleziono pliku.");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(storage.contentType(nazwa)))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(new FileSystemResource(sciezka));
    }
}