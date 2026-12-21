package com.airline.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@ControllerAdvice(basePackages = "com.airline.controller")
public class WebExceptionHandler {

    @ExceptionHandler(HttpException.class)
    public String handle(HttpException ex, HttpServletRequest request) {
        String uri = request.getRequestURI() == null ? "" : request.getRequestURI();
        if (uri.startsWith("/api/")) {
            throw ex;
        }
        HttpStatusCode status = ex.getStatusCode();
        if (HttpStatus.UNAUTHORIZED.isSameCodeAs(status)) {
            return "redirect:/login";
        }
        String kod = HttpStatus.NOT_FOUND.isSameCodeAs(status) ? "nie-znaleziono"
                : HttpStatus.FORBIDDEN.isSameCodeAs(status) ? "uprawnien"
                : "blad";
        String msg = URLEncoder.encode(
                ex.getMessage() == null ? "Operacja nie powiodła się." : ex.getMessage(),
                StandardCharsets.UTF_8);
        return "redirect:/wydarzenia?brak=" + kod + "&komunikat=" + msg;
    }
}