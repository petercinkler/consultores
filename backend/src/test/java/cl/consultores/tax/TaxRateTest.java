package cl.consultores.tax;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class TaxRateTest {

    private static final LocalDate JAN_2026 = LocalDate.of(2026, 1, 1);
    private static final LocalDate JAN_2027 = LocalDate.of(2027, 1, 1);

    private final TaxRate y2026 = new TaxRate(TaxKind.RETENCION_HONORARIOS, new BigDecimal("15.25"), JAN_2026,
            JAN_2027, null);

    @Test
    void endsAreExclusive() {
        assertThat(y2026.overlaps(JAN_2027, null)).isFalse();
        assertThat(y2026.overlaps(LocalDate.of(2025, 1, 1), JAN_2026)).isFalse();
    }

    @Test
    void anySharedDayOverlaps() {
        assertThat(y2026.overlaps(LocalDate.of(2026, 12, 31), null)).isTrue();
        assertThat(y2026.overlaps(LocalDate.of(2025, 6, 1), LocalDate.of(2026, 1, 2))).isTrue();
        assertThat(y2026.overlaps(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 1))).isTrue();
    }

    @Test
    void openEndedRateOverlapsEverythingAfterItsStart() {
        TaxRate iva = new TaxRate(TaxKind.IVA, new BigDecimal("19"), LocalDate.of(2003, 10, 1), null, null);

        assertThat(iva.isOpenEnded()).isTrue();
        assertThat(iva.overlaps(LocalDate.of(2090, 1, 1), null)).isTrue();
        iva.endOn(JAN_2027);
        assertThat(iva.overlaps(JAN_2027, null)).isFalse();
    }
}
