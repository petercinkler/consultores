package cl.consultores.uf;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;

import cl.consultores.shared.web.ApiException;

public class UfUnavailableException extends ApiException {

    public UfUnavailableException(LocalDate date) {
        super(HttpStatus.NOT_FOUND, "uf.unavailable", "No UF value available for " + date);
    }
}
