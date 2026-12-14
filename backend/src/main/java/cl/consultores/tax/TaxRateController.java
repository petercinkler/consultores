package cl.consultores.tax;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only for every signed-in user; creating rates (admin screen) arrives in phase 4. */
@RestController
@RequestMapping("/api/v1/tax-rates")
class TaxRateController {

    private final TaxRateService service;

    TaxRateController(TaxRateService service) {
        this.service = service;
    }

    @GetMapping
    List<TaxRateResponse> list() {
        return service.all().stream().map(TaxRateResponse::from).toList();
    }

    record TaxRateResponse(Long id, TaxKind kind, BigDecimal rate, LocalDate validFrom, LocalDate validTo,
            String legalBasis) {

        static TaxRateResponse from(TaxRate rate) {
            return new TaxRateResponse(rate.getId(), rate.getKind(), rate.getRate(), rate.getValidFrom(),
                    rate.getValidTo(), rate.getLegalBasis());
        }
    }
}
