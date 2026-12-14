package cl.consultores.contractor;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import cl.consultores.invoice.DocumentType;
import cl.consultores.invoice.InvoiceCurrency;
import cl.consultores.shared.chile.Rut;
import cl.consultores.shared.chile.RutConverter;
import cl.consultores.user.AppUser;

/** Billing profile of a CONTRACTOR user: who issues the documents, of which type, at which rate. */
@Entity
@Table(name = "contractor")
public class Contractor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private AppUser user;

    @Convert(converter = RutConverter.class)
    @Column(nullable = false, unique = true)
    private Rut rut;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false)
    private DocumentType documentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "rate_currency", nullable = false)
    private InvoiceCurrency rateCurrency;

    @Column(name = "hourly_rate", nullable = false, precision = 12, scale = 4)
    private BigDecimal hourlyRate;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Contractor() {
    }

    public Contractor(AppUser user, Rut rut, DocumentType documentType, InvoiceCurrency rateCurrency,
            BigDecimal hourlyRate) {
        this.user = user;
        this.rut = rut;
        this.documentType = documentType;
        this.rateCurrency = rateCurrency;
        this.hourlyRate = hourlyRate;
    }

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    /** What the contractor may change about themselves. The rate is agreed with the admin. */
    public void updateOwnProfile(Rut rut, DocumentType documentType) {
        this.rut = rut;
        this.documentType = documentType;
    }

    public void updateTerms(InvoiceCurrency rateCurrency, BigDecimal hourlyRate) {
        this.rateCurrency = rateCurrency;
        this.hourlyRate = hourlyRate;
    }

    public Long getId() {
        return id;
    }

    public AppUser getUser() {
        return user;
    }

    public Rut getRut() {
        return rut;
    }

    public DocumentType getDocumentType() {
        return documentType;
    }

    public InvoiceCurrency getRateCurrency() {
        return rateCurrency;
    }

    public BigDecimal getHourlyRate() {
        return hourlyRate;
    }

    public long getVersion() {
        return version;
    }
}
