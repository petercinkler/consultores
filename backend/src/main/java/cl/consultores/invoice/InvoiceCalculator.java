package cl.consultores.invoice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Chilean invoice math, as one pure function: no Spring, no database, no clock. Rates (IVA,
 * retention) and the UF value are inputs, chosen by the caller for the issue date.
 *
 * <h2>Rules</h2>
 * <ul>
 * <li>Hours come in quarter-hour steps. A line's amount is {@code hours × rate}.</li>
 * <li>CLP has no decimals. Each line is rounded to whole pesos (half up) and the subtotal is the
 * sum of rounded lines, so the printed lines always add up.</li>
 * <li>UF lines keep 4 decimals in UF, then convert to CLP at the snapshot UF value, rounded per
 * line, for the same reason.</li>
 * <li>Factura: {@code IVA = round(neto × IVA%)}, {@code total = neto + IVA}; the client pays the
 * total.</li>
 * <li>Boleta de honorarios: no IVA. {@code retención = round(bruto × retention%)}; the client pays
 * the contractor {@code líquido = bruto − retención} and the retención to SII.</li>
 * <li>Each tax amount is rounded once, on the subtotal, not per line.</li>
 * </ul>
 */
public final class InvoiceCalculator {

    private static final BigDecimal QUARTER_HOURS = new BigDecimal("4");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int UF_SCALE = 4;

    private InvoiceCalculator() {
    }

    public static InvoiceTotals calculate(Input input) {
        Objects.requireNonNull(input, "input");
        input.validate();

        List<LineAmount> lines = input.lines().stream().map(line -> amount(line, input)).toList();
        BigDecimal subtotalInCurrency = lines.stream()
                .map(LineAmount::amountInCurrency)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long subtotalClp = lines.stream().mapToLong(LineAmount::amountClp).sum();
        long tax = BigDecimal.valueOf(subtotalClp)
                .multiply(input.taxPercent())
                .divide(HUNDRED, 0, RoundingMode.HALF_UP)
                .longValueExact();

        return switch (input.documentType()) {
            case FACTURA -> new InvoiceTotals(input.documentType(), input.currency(), input.ufValue(),
                    input.taxPercent(), lines, subtotalInCurrency, subtotalClp, tax, 0,
                    subtotalClp + tax, subtotalClp + tax);
            case BOLETA_HONORARIOS -> new InvoiceTotals(input.documentType(), input.currency(), input.ufValue(),
                    input.taxPercent(), lines, subtotalInCurrency, subtotalClp, 0, tax,
                    subtotalClp, subtotalClp - tax);
        };
    }

    private static LineAmount amount(Line line, Input input) {
        BigDecimal raw = line.hours().multiply(line.rate());
        if (input.currency() == InvoiceCurrency.CLP) {
            BigDecimal clp = raw.setScale(0, RoundingMode.HALF_UP);
            return new LineAmount(line, clp, clp.longValueExact());
        }
        BigDecimal uf = raw.setScale(UF_SCALE, RoundingMode.HALF_UP);
        long clp = uf.multiply(input.ufValue()).setScale(0, RoundingMode.HALF_UP).longValueExact();
        return new LineAmount(line, uf, clp);
    }

    /**
     * @param rate       per hour, in {@code currency}
     */
    public record Line(String description, BigDecimal hours, BigDecimal rate) {
    }

    /**
     * @param ufValue    CLP per UF on the issue date; required when {@code currency} is UF
     * @param taxPercent IVA for a factura, retention for a boleta, e.g. {@code 19} or {@code 15.25}
     */
    public record Input(DocumentType documentType, InvoiceCurrency currency, BigDecimal ufValue,
            BigDecimal taxPercent, List<Line> lines) {

        void validate() {
            Objects.requireNonNull(documentType, "documentType");
            Objects.requireNonNull(currency, "currency");
            Objects.requireNonNull(taxPercent, "taxPercent");
            require(taxPercent.signum() >= 0 && taxPercent.compareTo(HUNDRED) < 0, "taxPercent must be in [0, 100)");
            if (currency == InvoiceCurrency.UF) {
                require(ufValue != null && ufValue.signum() > 0, "ufValue is required for UF invoices");
            }
            require(lines != null && !lines.isEmpty(), "an invoice needs at least one line");
            for (Line line : lines) {
                require(line.hours() != null && line.hours().signum() > 0, "hours must be positive");
                require(line.hours().multiply(QUARTER_HOURS).stripTrailingZeros().scale() <= 0,
                        "hours must be in quarter-hour steps");
                require(line.rate() != null && line.rate().signum() >= 0, "rate must not be negative");
            }
        }

        private static void require(boolean condition, String message) {
            if (!condition) {
                throw new IllegalArgumentException(message);
            }
        }
    }

    /**
     * @param amountInCurrency CLP (scale 0) or UF (scale 4)
     */
    public record LineAmount(Line line, BigDecimal amountInCurrency, long amountClp) {
    }

    /**
     * @param subtotalClp neto (factura) or bruto (boleta)
     * @param total       the document's total: neto + IVA, or bruto
     * @param payable     what the client pays the contractor: the total, or the líquido
     */
    public record InvoiceTotals(DocumentType documentType, InvoiceCurrency currency, BigDecimal ufValue,
            BigDecimal taxPercent, List<LineAmount> lines, BigDecimal subtotalInCurrency, long subtotalClp,
            long iva, long retencion, long total, long payable) {
    }
}
