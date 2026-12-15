package cl.consultores.tax;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import cl.consultores.shared.chile.ChileTime;
import cl.consultores.tax.TaxRateController.TaxRateResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The "Impuestos y UF" admin screen: new IVA and retention rates take effect without a deploy. */
@RestController
@RequestMapping("/api/v1/admin/tax-rates")
@PreAuthorize("hasRole('ADMIN')")
class AdminTaxRateController {

    private final TaxRateService service;
    private final Clock clock;

    AdminTaxRateController(TaxRateService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TaxRateResponse create(@Valid @RequestBody TaxRateRequest request) {
        String basis = request.legalBasis() == null || request.legalBasis().isBlank() ? null : request.legalBasis().trim();
        return TaxRateResponse.from(service.create(request.kind(), request.rate(), request.validFrom(),
                request.validTo(), basis));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        service.deleteFuture(id, ChileTime.today(clock));
    }

    /** {@code rate} is a percent with at most two decimals, like the {@code numeric(5,2)} column. */
    record TaxRateRequest(
            @NotNull TaxKind kind,
            @NotNull @DecimalMin("0") @DecimalMax(value = "100", inclusive = false) @Digits(integer = 2, fraction = 2) BigDecimal rate,
            @NotNull LocalDate validFrom,
            LocalDate validTo,
            @Size(max = 200) String legalBasis) {
    }
}
