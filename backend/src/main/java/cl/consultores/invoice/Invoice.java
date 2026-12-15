package cl.consultores.invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import cl.consultores.client.Client;
import cl.consultores.invoice.InvoiceCalculator.InvoiceTotals;
import cl.consultores.shared.web.BusinessRuleException;
import cl.consultores.sii.SiiAnswer;
import cl.consultores.sii.SiiSubmission;
import cl.consultores.user.AppUser;

/**
 * A document from the firm to a client. Everything that decides its amounts (UF value, tax percent,
 * totals) is a snapshot taken when it was issued.
 *
 * <p>Lifecycle: ISSUED → PAID (only once SII accepted it), or ISSUED → VOID (which frees its hours).
 */
@Entity
@Table(name = "invoice")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Reserved from {@code invoice_number_seq} before the document is sent to SII. */
    @Column(nullable = false, updatable = false)
    private long number;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id")
    private Client client;

    @Column(name = "period_from", nullable = false)
    private LocalDate periodFrom;

    @Column(name = "period_to", nullable = false)
    private LocalDate periodTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false)
    private DocumentType documentType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceCurrency currency;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "uf_date")
    private LocalDate ufDate;

    @Column(name = "uf_value", precision = 10, scale = 2)
    private BigDecimal ufValue;

    @Column(name = "tax_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxPercent;

    @Column(nullable = false, precision = 16, scale = 4)
    private BigDecimal subtotal;

    @Column(name = "subtotal_clp", nullable = false)
    private long subtotalClp;

    @Column(nullable = false)
    private long iva;

    @Column(nullable = false)
    private long retencion;

    @Column(nullable = false)
    private long total;

    @Column(nullable = false)
    private long payable;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status = InvoiceStatus.ISSUED;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "issued_by")
    private AppUser issuedBy;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "paid_on")
    private LocalDate paidOn;

    @Column(name = "voided_at")
    private Instant voidedAt;

    @Column(name = "void_reason")
    private String voidReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "sii_status", nullable = false)
    private SiiStatus siiStatus;

    @Column(name = "sii_track_id", nullable = false)
    private String siiTrackId;

    @Column(name = "sii_folio", nullable = false)
    private long siiFolio;

    @Column(name = "sii_sent_at", nullable = false)
    private Instant siiSentAt;

    @Column(name = "sii_answered_at")
    private Instant siiAnsweredAt;

    @Column(name = "sii_message")
    private String siiMessage;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<InvoiceLine> lines = new ArrayList<>();

    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Invoice() {
    }

    /**
     * A new invoice, not yet sent to SII. {@code totals} must come from {@link InvoiceCalculator}
     * for the same lines, in the same order.
     */
    Invoice(long number, Client client, LocalDate periodFrom, LocalDate periodTo, LocalDate issueDate, LocalDate ufDate,
            InvoiceTotals totals, List<InvoiceLine> lines, AppUser issuedBy, Instant issuedAt) {
        this.number = number;
        this.client = client;
        this.periodFrom = periodFrom;
        this.periodTo = periodTo;
        this.documentType = totals.documentType();
        this.currency = totals.currency();
        this.issueDate = issueDate;
        this.ufDate = totals.currency() == InvoiceCurrency.UF ? ufDate : null;
        this.ufValue = totals.currency() == InvoiceCurrency.UF ? totals.ufValue() : null;
        this.taxPercent = totals.taxPercent();
        this.subtotal = totals.subtotalInCurrency();
        this.subtotalClp = totals.subtotalClp();
        this.iva = totals.iva();
        this.retencion = totals.retencion();
        this.total = totals.total();
        this.payable = totals.payable();
        this.issuedBy = issuedBy;
        this.issuedAt = issuedAt;
        for (InvoiceLine line : lines) {
            line.attachTo(this, this.lines.size());
            this.lines.add(line);
        }
    }

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    void sent(SiiSubmission submission) {
        this.siiStatus = SiiStatus.ENVIADO;
        this.siiTrackId = submission.trackId();
        this.siiFolio = submission.folio();
        this.siiSentAt = submission.sentAt();
    }

    void siiAnswered(SiiAnswer answer) {
        if (siiStatus != SiiStatus.ENVIADO) {
            return;
        }
        this.siiStatus = answer.accepted() ? SiiStatus.ACEPTADO : SiiStatus.RECHAZADO;
        this.siiMessage = answer.message();
        this.siiAnsweredAt = answer.answeredAt();
    }

    void markPaid(LocalDate paidOn, LocalDate today) {
        if (status != InvoiceStatus.ISSUED || siiStatus != SiiStatus.ACEPTADO) {
            throw new BusinessRuleException("invoice.not-payable",
                    "Only an issued invoice that SII accepted can be paid (status " + status + ", SII " + siiStatus + ")");
        }
        if (paidOn.isBefore(issueDate) || paidOn.isAfter(today)) {
            throw new BusinessRuleException("invoice.paid-on-invalid",
                    "Payment date must be between the issue date and today: " + paidOn);
        }
        this.status = InvoiceStatus.PAID;
        this.paidOn = paidOn;
    }

    /** Cancels the invoice and frees its hours for another invoice. */
    void voidIt(String reason, Instant now) {
        if (status != InvoiceStatus.ISSUED) {
            throw new BusinessRuleException("invoice.not-voidable", "Only an issued invoice can be voided, not " + status);
        }
        this.status = InvoiceStatus.VOID;
        this.voidReason = reason;
        this.voidedAt = now;
        lines.forEach(InvoiceLine::releaseEntries);
    }

    public Long getId() {
        return id;
    }

    public long getNumber() {
        return number;
    }

    public Client getClient() {
        return client;
    }

    public LocalDate getPeriodFrom() {
        return periodFrom;
    }

    public LocalDate getPeriodTo() {
        return periodTo;
    }

    public DocumentType getDocumentType() {
        return documentType;
    }

    public InvoiceCurrency getCurrency() {
        return currency;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getUfDate() {
        return ufDate;
    }

    public BigDecimal getUfValue() {
        return ufValue;
    }

    public BigDecimal getTaxPercent() {
        return taxPercent;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public long getSubtotalClp() {
        return subtotalClp;
    }

    public long getIva() {
        return iva;
    }

    public long getRetencion() {
        return retencion;
    }

    public long getTotal() {
        return total;
    }

    public long getPayable() {
        return payable;
    }

    public InvoiceStatus getStatus() {
        return status;
    }

    public AppUser getIssuedBy() {
        return issuedBy;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public LocalDate getPaidOn() {
        return paidOn;
    }

    public Instant getVoidedAt() {
        return voidedAt;
    }

    public String getVoidReason() {
        return voidReason;
    }

    public SiiStatus getSiiStatus() {
        return siiStatus;
    }

    public String getSiiTrackId() {
        return siiTrackId;
    }

    public long getSiiFolio() {
        return siiFolio;
    }

    public Instant getSiiSentAt() {
        return siiSentAt;
    }

    public Instant getSiiAnsweredAt() {
        return siiAnsweredAt;
    }

    public String getSiiMessage() {
        return siiMessage;
    }

    public List<InvoiceLine> getLines() {
        return lines;
    }

    public long getVersion() {
        return version;
    }
}
