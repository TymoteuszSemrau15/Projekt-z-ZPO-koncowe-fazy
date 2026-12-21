package com.airline.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PowiadomienieScheduler {

    private final PowiadomienieService service;

    @Scheduled(cron = "0 15 7 * * *", zone = "Europe/Warsaw")
    public void rano() {
        try {
            PowiadomienieService.Wynik w = service.generujPrzypomnienia();
            log.info("Przypomnienia: proby={}, wydarzenia={}", w.proby(), w.wydarzenia());
        } catch (Exception e) {
            log.warn("Nie wygenerowano przypomnień: {}", e.getMessage());
        }
    }
}