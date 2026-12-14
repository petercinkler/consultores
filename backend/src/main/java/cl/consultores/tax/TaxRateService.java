package cl.consultores.tax;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TaxRateService {

    private final TaxRateRepository rates;

    TaxRateService(TaxRateRepository rates) {
        this.rates = rates;
    }

    /** The percent in force on {@code date}, e.g. 15.25 for the 2026 retention. */
    public BigDecimal percentOn(TaxKind kind, LocalDate date) {
        return rates.findInForce(kind, date)
                .map(TaxRate::getRate)
                .orElseThrow(() -> new TaxRateMissingException(kind, date));
    }

    public List<TaxRate> all() {
        return rates.findAll(Sort.by("kind", "validFrom"));
    }
}
