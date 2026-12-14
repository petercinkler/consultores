package cl.consultores.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import cl.consultores.invoice.InvoiceCalculator.Input;
import cl.consultores.invoice.InvoiceCalculator.InvoiceTotals;
import cl.consultores.invoice.InvoiceCalculator.Line;

class InvoiceCalculatorTest {

    private static final BigDecimal IVA = new BigDecimal("19");

    private static Line line(String hours, String rate) {
        return new Line("Desarrollo", new BigDecimal(hours), new BigDecimal(rate));
    }

    private static InvoiceTotals clp(DocumentType type, String percent, Line... lines) {
        return InvoiceCalculator.calculate(
                new Input(type, InvoiceCurrency.CLP, null, new BigDecimal(percent), List.of(lines)));
    }

    @Test
    void facturaAddsIvaOnTopOfNeto() {
        InvoiceTotals t = clp(DocumentType.FACTURA, "19", line("40", "35000"), line("28", "35000"));

        assertThat(t.subtotalClp()).isEqualTo(2_380_000);
        assertThat(t.iva()).isEqualTo(452_200);
        assertThat(t.retencion()).isZero();
        assertThat(t.total()).isEqualTo(2_832_200);
        assertThat(t.payable()).isEqualTo(2_832_200);
    }

    @ParameterizedTest(name = "{0}: {1}% of 1.000.000")
    @CsvSource({
            "2019, 10.00, 100000, 900000",
            "2024, 13.75, 137500, 862500",
            "2025, 14.50, 145000, 855000",
            "2026, 15.25, 152500, 847500",
            "2027, 16.00, 160000, 840000",
            "2028, 17.00, 170000, 830000",
    })
    void boletaWithholdsTheRetentionOfItsYear(int year, String percent, long retencion, long liquido) {
        InvoiceTotals t = clp(DocumentType.BOLETA_HONORARIOS, percent, line("40", "25000"));

        assertThat(t.subtotalClp()).isEqualTo(1_000_000);
        assertThat(t.iva()).as("boletas de honorarios carry no IVA").isZero();
        assertThat(t.retencion()).isEqualTo(retencion);
        assertThat(t.total()).isEqualTo(1_000_000);
        assertThat(t.payable()).isEqualTo(liquido);
    }

    @Test
    void ivaRoundsHalfUpOnceOnTheNeto() {
        // 1.234.550 × 19 % = 234.564,5 → 234.565
        assertThat(clp(DocumentType.FACTURA, "19", line("1", "1234550")).iva()).isEqualTo(234_565);
        // 1.234.567 × 19 % = 234.567,73 → 234.568
        assertThat(clp(DocumentType.FACTURA, "19", line("1", "1234567")).iva()).isEqualTo(234_568);
    }

    @Test
    void retentionRoundsHalfUpOnceOnTheBruto() {
        // 1.000.002 × 15,25 % = 152.500,305 → 152.500
        InvoiceTotals t = clp(DocumentType.BOLETA_HONORARIOS, "15.25", line("1", "1000002"));
        assertThat(t.retencion()).isEqualTo(152_500);
        assertThat(t.payable()).isEqualTo(847_502);
    }

    @Test
    void taxIsRoundedOnTheSubtotalNotPerLine() {
        // Per line it would be 3 × round(12 × 0,19 = 2,28) = 6; on the subtotal, round(36 × 0,19 = 6,84) = 7.
        InvoiceTotals t = clp(DocumentType.FACTURA, "19", line("1", "12"), line("1", "12"), line("1", "12"));
        assertThat(t.iva()).isEqualTo(7);
    }

    @Test
    void clpLinesRoundToWholePesosAndAddUp() {
        // 0,25 h × 33.333 = 8.333,25 → 8.333; 1,75 h × 33.333 = 58.332,75 → 58.333
        InvoiceTotals t = clp(DocumentType.FACTURA, "19", line("0.25", "33333"), line("1.75", "33333"));
        assertThat(t.lines()).extracting(InvoiceCalculator.LineAmount::amountClp).containsExactly(8_333L, 58_333L);
        assertThat(t.subtotalClp()).isEqualTo(66_666);
    }

    @Test
    void ufInvoiceConvertsEachLineAtTheSnapshotValue() {
        BigDecimal uf = new BigDecimal("39727.85");
        InvoiceTotals t = InvoiceCalculator.calculate(new Input(DocumentType.FACTURA, InvoiceCurrency.UF, uf, IVA,
                List.of(line("10", "1.5"), line("2.5", "1.25"))));

        // 15 UF × 39.727,85 = 595.917,75 → 595.918 ; 3,125 UF × 39.727,85 = 124.149,53 → 124.150
        assertThat(t.lines()).extracting(InvoiceCalculator.LineAmount::amountClp)
                .containsExactly(595_918L, 124_150L);
        assertThat(t.subtotalInCurrency()).isEqualByComparingTo("18.125");
        assertThat(t.subtotalClp()).isEqualTo(720_068);
        assertThat(t.iva()).isEqualTo(136_813); // 720.068 × 19 % = 136.812,92
        assertThat(t.total()).isEqualTo(856_881);
        assertThat(t.ufValue()).isEqualByComparingTo(uf);
    }

    @Test
    void ufBoleta() {
        InvoiceTotals t = InvoiceCalculator.calculate(new Input(DocumentType.BOLETA_HONORARIOS, InvoiceCurrency.UF,
                new BigDecimal("40000"), new BigDecimal("15.25"), List.of(line("20", "1"))));
        assertThat(t.subtotalClp()).isEqualTo(800_000);
        assertThat(t.retencion()).isEqualTo(122_000);
        assertThat(t.payable()).isEqualTo(678_000);
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> clp(DocumentType.FACTURA, "19")).hasMessageContaining("at least one line");
        assertThatThrownBy(() -> clp(DocumentType.FACTURA, "19", line("1.1", "1000"))).hasMessageContaining("quarter-hour");
        assertThatThrownBy(() -> clp(DocumentType.FACTURA, "19", line("0", "1000"))).hasMessageContaining("positive");
        assertThatThrownBy(() -> clp(DocumentType.FACTURA, "19", line("1", "-1"))).hasMessageContaining("negative");
        assertThatThrownBy(() -> clp(DocumentType.FACTURA, "100", line("1", "1"))).hasMessageContaining("taxPercent");
        assertThatThrownBy(() -> InvoiceCalculator.calculate(new Input(DocumentType.FACTURA, InvoiceCurrency.UF,
                null, IVA, List.of(line("1", "1"))))).hasMessageContaining("ufValue");
    }
}
