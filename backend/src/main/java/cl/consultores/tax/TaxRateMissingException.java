package cl.consultores.tax;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;

import cl.consultores.shared.web.ApiException;

public class TaxRateMissingException extends ApiException {

    public TaxRateMissingException(TaxKind kind, LocalDate date) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "tax.rate-missing", "No " + kind + " rate in force on " + date);
    }
}
