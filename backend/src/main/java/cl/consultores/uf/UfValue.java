package cl.consultores.uf;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "uf_value")
public class UfValue {

    @Id
    private LocalDate date;

    /** CLP per UF. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal value;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UfSource source;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    protected UfValue() {
    }

    UfValue(LocalDate date, BigDecimal value, UfSource source, Instant fetchedAt) {
        this.date = date;
        this.value = value;
        this.source = source;
        this.fetchedAt = fetchedAt;
    }

    public LocalDate getDate() {
        return date;
    }

    public BigDecimal getValue() {
        return value;
    }

    public UfSource getSource() {
        return source;
    }

    public Instant getFetchedAt() {
        return fetchedAt;
    }
}
