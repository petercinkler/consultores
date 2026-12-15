package cl.consultores.invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

import cl.consultores.client.Client;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request and response bodies of the invoicing API. */
public final class InvoiceViews {

    private InvoiceViews() {
    }

    /** A client the signed-in user may invoice. Inactive clients are listed too: their hours stay billable. */
    public record ClientOption(Long id, String rut, String razonSocial, boolean active) {

        static ClientOption of(Client client) {
            return new ClientOption(client.getId(), client.getRut().normalized(), client.getRazonSocial(),
                    client.isActive());
        }
    }

    /**
     * Approved, unbilled hours of one contractor on one project within the period: one candidate
     * invoice line. The rate is the contractor's agreed rate, in its own currency.
     */
    public record BillableGroup(Long projectId, String projectName, Long contractorId, String contractorName,
            BigDecimal hours, int entries, LocalDate firstDate, LocalDate lastDate, BigDecimal rate,
            InvoiceCurrency rateCurrency) {
    }

    public record OverlappingInvoice(Long id, long number, LocalDate periodFrom, LocalDate periodTo,
            InvoiceStatus status) {

        static OverlappingInvoice of(Invoice invoice) {
            return new OverlappingInvoice(invoice.getId(), invoice.getNumber(), invoice.getPeriodFrom(),
                    invoice.getPeriodTo(), invoice.getStatus());
        }
    }

    /** The wizard's content, sent once to preview the server's figures and once to issue. */
    public record DraftRequest(
            @NotNull Long clientId,
            @NotNull LocalDate periodFrom,
            @NotNull LocalDate periodTo,
            @NotNull DocumentType documentType,
            @NotNull InvoiceCurrency currency,
            LocalDate ufDate,
            @NotEmpty @Size(max = 100) List<@Valid @NotNull LineRequest> lines) {
    }

    /** @param rate per hour, in the invoice's currency */
    public record LineRequest(
            @NotNull Long projectId,
            @NotNull Long contractorId,
            @NotBlank @Size(max = 300) String description,
            @NotNull @DecimalMin(value = "0.25") @Digits(integer = 6, fraction = 2) BigDecimal hours,
            @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 4) BigDecimal rate) {
    }

    /** The server's calculation for a draft: what the invoice will say if issued today. */
    public record Preview(DocumentType documentType, InvoiceCurrency currency, LocalDate issueDate,
            LocalDate ufDate, BigDecimal ufValue, BigDecimal taxPercent, List<PreviewLine> lines,
            BigDecimal subtotal, long subtotalClp, long iva, long retencion, long total, long payable) {
    }

    public record PreviewLine(Long projectId, Long contractorId, String description, BigDecimal hours,
            BigDecimal rate, BigDecimal amount, long amountClp) {
    }

    public record InvoiceSummary(Long id, long number, Long clientId, String clientName, String clientRut,
            LocalDate periodFrom, LocalDate periodTo, DocumentType documentType, InvoiceCurrency currency,
            LocalDate issueDate, long total, long payable, InvoiceStatus status, SiiStatus siiStatus) {

        static InvoiceSummary of(Invoice i) {
            return new InvoiceSummary(i.getId(), i.getNumber(), i.getClient().getId(), i.getClient().getRazonSocial(),
                    i.getClient().getRut().normalized(), i.getPeriodFrom(), i.getPeriodTo(), i.getDocumentType(),
                    i.getCurrency(), i.getIssueDate(), i.getTotal(), i.getPayable(), i.getStatus(), i.getSiiStatus());
        }
    }

    public record InvoiceDetail(Long id, long number, ClientInfo client, LocalDate periodFrom, LocalDate periodTo,
            DocumentType documentType, InvoiceCurrency currency, LocalDate issueDate, LocalDate ufDate,
            BigDecimal ufValue, BigDecimal taxPercent, List<DetailLine> lines, BigDecimal subtotal, long subtotalClp,
            long iva, long retencion, long total, long payable, InvoiceStatus status, String issuedBy,
            Instant issuedAt, LocalDate paidOn, Instant voidedAt, String voidReason, Sii sii, long version) {

        static InvoiceDetail of(Invoice i) {
            Client c = i.getClient();
            return new InvoiceDetail(i.getId(), i.getNumber(),
                    new ClientInfo(c.getId(), c.getRut().normalized(), c.getRazonSocial(), c.getGiro(),
                            c.getDireccion(), c.getComuna()),
                    i.getPeriodFrom(), i.getPeriodTo(), i.getDocumentType(), i.getCurrency(), i.getIssueDate(),
                    i.getUfDate(), i.getUfValue(), i.getTaxPercent(),
                    i.getLines().stream().map(DetailLine::of).toList(), i.getSubtotal(), i.getSubtotalClp(),
                    i.getIva(), i.getRetencion(), i.getTotal(), i.getPayable(), i.getStatus(),
                    i.getIssuedBy().getDisplayName(), i.getIssuedAt(), i.getPaidOn(), i.getVoidedAt(),
                    i.getVoidReason(), Sii.of(i), i.getVersion());
        }
    }

    public record ClientInfo(Long id, String rut, String razonSocial, String giro, String direccion, String comuna) {
    }

    public record DetailLine(Long projectId, String projectName, Long contractorId, String contractorName,
            String description, BigDecimal hours, BigDecimal rate, BigDecimal amount, long amountClp) {

        static DetailLine of(InvoiceLine l) {
            return new DetailLine(l.getProject().getId(), l.getProject().getName(), l.getContractor().getId(),
                    l.getContractor().getUser().getDisplayName(), l.getDescription(), l.getHours(), l.getRate(),
                    l.getAmount(), l.getAmountClp());
        }
    }

    /** The simulated SII's side of the document. {@code simulated} is always true: no real DTE is sent. */
    public record Sii(SiiStatus status, long folio, String trackId, Instant sentAt, Instant answeredAt,
            String message, boolean simulated) {

        static Sii of(Invoice i) {
            return new Sii(i.getSiiStatus(), i.getSiiFolio(), i.getSiiTrackId(), i.getSiiSentAt(),
                    i.getSiiAnsweredAt(), i.getSiiMessage(), true);
        }
    }

    public record PayRequest(@NotNull Long version, @NotNull LocalDate paidOn) {
    }

    public record VoidRequest(@NotNull Long version, @NotBlank @Size(max = 300) String reason) {
    }

    /** A contractor's view of an invoice: the header and only their own lines. */
    public record ContractorDocument(Long id, long number, String clientName, String clientRut,
            DocumentType documentType, InvoiceCurrency currency, LocalDate issueDate, LocalDate periodFrom,
            LocalDate periodTo, InvoiceStatus status, SiiStatus siiStatus, BigDecimal hours, long amountClp,
            List<String> projects) {
    }

    /** A page of results, without Spring's internal page structure. */
    public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

        static <S, T> PageResponse<T> of(Page<S> page, Function<S, T> map) {
            return new PageResponse<>(page.getContent().stream().map(map).toList(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }
}
