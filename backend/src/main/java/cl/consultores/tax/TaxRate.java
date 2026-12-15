package cl.consultores.tax;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A rate in force from {@code validFrom} (inclusive) to {@code validTo} (exclusive, or open). */
@Entity
@Table(name = "tax_rate")
public class TaxRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaxKind kind;

    /** Percent, e.g. 15.25. */
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal rate;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(name = "valid_to")
    private LocalDate validTo;

    @Column(name = "legal_basis")
    private String legalBasis;

    protected TaxRate() {
    }

    TaxRate(TaxKind kind, BigDecimal rate, LocalDate validFrom, LocalDate validTo, String legalBasis) {
        this.kind = kind;
        this.rate = rate;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.legalBasis = legalBasis;
    }

    boolean isOpenEnded() {
        return validTo == null;
    }

    /** Ends this rate where the next one starts. */
    void endOn(LocalDate validTo) {
        this.validTo = validTo;
    }

    boolean overlaps(LocalDate from, LocalDate to) {
        boolean startsBeforeOtherEnds = to == null || validFrom.isBefore(to);
        boolean endsAfterOtherStarts = validTo == null || validTo.isAfter(from);
        return startsBeforeOtherEnds && endsAfterOtherStarts;
    }

    public Long getId() {
        return id;
    }

    public TaxKind getKind() {
        return kind;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public LocalDate getValidFrom() {
        return validFrom;
    }

    public LocalDate getValidTo() {
        return validTo;
    }

    public String getLegalBasis() {
        return legalBasis;
    }
}
