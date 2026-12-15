package cl.consultores.tax;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.consultores.shared.web.BadRequestException;
import cl.consultores.shared.web.BusinessRuleException;
import cl.consultores.shared.web.ConflictException;
import cl.consultores.shared.web.NotFoundException;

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

    /**
     * Adds a rate. When it starts while an open-ended rate of the same kind is in force, that rate
     * is ended on the new one's first day, which is how a rate change is entered. Any other
     * overlap is refused; the database's exclusion constraint backs this up.
     */
    @Transactional
    public TaxRate create(TaxKind kind, BigDecimal rate, LocalDate validFrom, LocalDate validTo, String legalBasis) {
        if (validTo != null && !validTo.isAfter(validFrom)) {
            throw new BadRequestException("tax.period-invalid", "valid_to must be after valid_from");
        }
        List<TaxRate> sameKind = rates.findByKindOrderByValidFrom(kind);
        TaxRate toEnd = sameKind.stream()
                .filter(r -> r.isOpenEnded() && r.getValidFrom().isBefore(validFrom))
                .findFirst()
                .orElse(null);
        for (TaxRate other : sameKind) {
            if (other != toEnd && other.overlaps(validFrom, validTo)) {
                throw new ConflictException("tax.rate-overlap", "Overlaps the " + other.getRate() + "% rate from "
                        + other.getValidFrom());
            }
        }
        if (toEnd != null) {
            toEnd.endOn(validFrom);
            rates.flush(); // before the insert: the database checks the overlap on every statement
        }
        return rates.saveAndFlush(new TaxRate(kind, rate, validFrom, validTo, legalBasis));
    }

    /**
     * Deletes a rate that is not in force yet (a mistake, or a change that was called off). The
     * rate before it, if it ended where this one started, takes over its period again.
     */
    @Transactional
    public void deleteFuture(long id, LocalDate today) {
        TaxRate rate = rates.findById(id).orElseThrow(() -> new NotFoundException("tax.rate-not-found", "No rate " + id));
        if (!rate.getValidFrom().isAfter(today)) {
            throw new BusinessRuleException("tax.rate-not-deletable",
                    "Only rates that start after today can be deleted; this one starts " + rate.getValidFrom());
        }
        TaxRate previous = rates.findByKindOrderByValidFrom(rate.getKind()).stream()
                .filter(r -> rate.getValidFrom().equals(r.getValidTo()))
                .findFirst()
                .orElse(null);
        rates.delete(rate);
        rates.flush(); // free the period before the previous rate extends into it
        if (previous != null) {
            previous.endOn(rate.getValidTo());
        }
    }
}
