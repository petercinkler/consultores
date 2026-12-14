package cl.consultores.indicators;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.consultores.shared.chile.ChileTime;
import cl.consultores.tax.TaxKind;
import cl.consultores.tax.TaxRateService;
import cl.consultores.uf.UfService;
import cl.consultores.uf.UfSource;
import cl.consultores.uf.UfUnavailableException;
import cl.consultores.uf.UfValue;

/** The figures that drive invoicing on a given day (today in Chile by default), in one call. */
@RestController
@RequestMapping("/api/v1/indicators")
class IndicatorsController {

    private final UfService uf;
    private final TaxRateService taxRates;
    private final Clock clock;

    IndicatorsController(UfService uf, TaxRateService taxRates, Clock clock) {
        this.uf = uf;
        this.taxRates = taxRates;
        this.clock = clock;
    }

    @GetMapping
    Indicators indicators(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate day = date != null ? date : ChileTime.today(clock);
        Uf ufOfDay;
        try {
            UfValue value = uf.valueOn(day);
            ufOfDay = new Uf(value.getValue(), value.getSource());
        } catch (UfUnavailableException e) {
            ufOfDay = null;
        }
        return new Indicators(day, ufOfDay, taxRates.percentOn(TaxKind.IVA, day),
                taxRates.percentOn(TaxKind.RETENCION_HONORARIOS, day));
    }

    /** {@code uf} is null when no value is known for the day. Rates are percents. */
    record Indicators(LocalDate date, Uf uf, BigDecimal iva, BigDecimal retencionHonorarios) {
    }

    record Uf(BigDecimal value, UfSource source) {
    }
}
