package cl.consultores.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import cl.consultores.client.Client;
import cl.consultores.invoice.InvoiceCalculator.Input;
import cl.consultores.invoice.InvoiceCalculator.Line;
import cl.consultores.shared.chile.Rut;
import cl.consultores.shared.web.BusinessRuleException;
import cl.consultores.sii.SiiAnswer;
import cl.consultores.sii.SiiSubmission;
import cl.consultores.user.AppUser;
import cl.consultores.user.Role;

class InvoiceTest {

    private static final LocalDate ISSUED = LocalDate.of(2026, 12, 15);
    private static final Instant NOW = Instant.parse("2026-12-15T15:00:00Z");

    @Test
    void snapshotsTheCalculatorTotals() {
        Invoice invoice = issued(DocumentType.BOLETA_HONORARIOS);

        assertThat(invoice.getSubtotalClp()).isEqualTo(350_000);
        assertThat(invoice.getRetencion()).isEqualTo(53_375);
        assertThat(invoice.getPayable()).isEqualTo(296_625);
        assertThat(invoice.getUfValue()).isNull();
        assertThat(invoice.getLines()).extracting(InvoiceLine::getPosition).containsExactly(0);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.ISSUED);
        assertThat(invoice.getSiiStatus()).isEqualTo(SiiStatus.ENVIADO);
    }

    @Test
    void canBePaidOnlyOnceSiiAccepted() {
        Invoice invoice = issued(DocumentType.FACTURA);
        assertThatThrownBy(() -> invoice.markPaid(ISSUED, ISSUED))
                .isInstanceOf(BusinessRuleException.class).hasFieldOrPropertyWithValue("code", "invoice.not-payable");

        invoice.siiAnswered(new SiiAnswer(true, "ok", NOW));
        invoice.markPaid(ISSUED, ISSUED);

        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoice.getPaidOn()).isEqualTo(ISSUED);
    }

    @Test
    void rejectedInvoiceCannotBePaid() {
        Invoice invoice = issued(DocumentType.FACTURA);
        invoice.siiAnswered(new SiiAnswer(false, "no", NOW));

        assertThatThrownBy(() -> invoice.markPaid(ISSUED, ISSUED))
                .hasFieldOrPropertyWithValue("code", "invoice.not-payable");
    }

    @Test
    void paymentDateMustFallBetweenIssueAndToday() {
        Invoice invoice = issued(DocumentType.FACTURA);
        invoice.siiAnswered(new SiiAnswer(true, "ok", NOW));

        assertThatThrownBy(() -> invoice.markPaid(ISSUED.minusDays(1), ISSUED.plusDays(5)))
                .hasFieldOrPropertyWithValue("code", "invoice.paid-on-invalid");
        assertThatThrownBy(() -> invoice.markPaid(ISSUED.plusDays(6), ISSUED.plusDays(5)))
                .hasFieldOrPropertyWithValue("code", "invoice.paid-on-invalid");
    }

    @Test
    void voidingFreesTheHoursButKeepsTheLines() {
        Invoice invoice = issued(DocumentType.FACTURA);

        invoice.voidIt("Error en el período", NOW);

        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.VOID);
        assertThat(invoice.getVoidReason()).isEqualTo("Error en el período");
        assertThat(invoice.getLines()).hasSize(1);
        assertThat(invoice.getLines().getFirst().getEntryIds()).isEmpty();
        assertThat(invoice.getLines().getFirst().getHours()).isEqualByComparingTo("10");
    }

    @Test
    void paidOrVoidInvoiceCannotBeVoided() {
        Invoice paid = issued(DocumentType.FACTURA);
        paid.siiAnswered(new SiiAnswer(true, "ok", NOW));
        paid.markPaid(ISSUED, ISSUED);
        assertThatThrownBy(() -> paid.voidIt("x", NOW)).hasFieldOrPropertyWithValue("code", "invoice.not-voidable");

        Invoice voided = issued(DocumentType.FACTURA);
        voided.voidIt("x", NOW);
        assertThatThrownBy(() -> voided.voidIt("y", NOW)).hasFieldOrPropertyWithValue("code", "invoice.not-voidable");
    }

    @Test
    void firstSiiAnswerIsFinal() {
        Invoice invoice = issued(DocumentType.FACTURA);
        invoice.siiAnswered(new SiiAnswer(false, "rechazado", NOW));
        invoice.siiAnswered(new SiiAnswer(true, "aceptado", NOW.plusSeconds(5)));

        assertThat(invoice.getSiiStatus()).isEqualTo(SiiStatus.RECHAZADO);
        assertThat(invoice.getSiiMessage()).isEqualTo("rechazado");
    }

    private static Invoice issued(DocumentType type) {
        BigDecimal percent = type == DocumentType.FACTURA ? new BigDecimal("19") : new BigDecimal("15.25");
        var totals = InvoiceCalculator.calculate(new Input(type, InvoiceCurrency.CLP, null, percent,
                List.of(new Line("API de pagos", new BigDecimal("10"), new BigDecimal("35000")))));
        var amount = totals.lines().getFirst();
        InvoiceLine line = new InvoiceLine(null, null, "API de pagos", amount.line().hours(), amount.line().rate(),
                amount.amountInCurrency(), amount.amountClp(), Set.of(1L, 2L, 3L));
        Invoice invoice = new Invoice(1001, new Client(Rut.parse("76543210-3"), "Banco Demo S.A."),
                ISSUED.minusDays(30), ISSUED, ISSUED, null, totals, List.of(line),
                new AppUser("manager@demo.cl", "x", "Rodrigo Soto", Role.MANAGER), NOW);
        invoice.sent(new SiiSubmission("SIM-1", 1001, NOW));
        return invoice;
    }
}
