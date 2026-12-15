package cl.consultores.invoice;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import cl.consultores.contractor.Contractor;
import cl.consultores.project.Project;

/** One contractor's hours on one project, as billed. */
@Entity
@Table(name = "invoice_line")
public class InvoiceLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id")
    private Invoice invoice;

    @Column(nullable = false)
    private int position;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id")
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contractor_id")
    private Contractor contractor;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal hours;

    /** Per hour, in the invoice's currency. */
    @Column(nullable = false, precision = 12, scale = 4)
    private BigDecimal rate;

    /** In the invoice's currency: CLP (scale 0) or UF (scale 4). */
    @Column(nullable = false, precision = 16, scale = 4)
    private BigDecimal amount;

    @Column(name = "amount_clp", nullable = false)
    private long amountClp;

    /** The time entries this line bills; emptied when the invoice is voided. */
    @ElementCollection
    @CollectionTable(name = "invoice_line_entry", joinColumns = @JoinColumn(name = "invoice_line_id"))
    @Column(name = "time_entry_id")
    private Set<Long> entryIds = new HashSet<>();

    protected InvoiceLine() {
    }

    InvoiceLine(Project project, Contractor contractor, String description, BigDecimal hours, BigDecimal rate,
            BigDecimal amount, long amountClp, Set<Long> entryIds) {
        this.project = project;
        this.contractor = contractor;
        this.description = description;
        this.hours = hours;
        this.rate = rate;
        this.amount = amount;
        this.amountClp = amountClp;
        this.entryIds.addAll(entryIds);
    }

    void attachTo(Invoice invoice, int position) {
        this.invoice = invoice;
        this.position = position;
    }

    void releaseEntries() {
        entryIds.clear();
    }

    public Long getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public Project getProject() {
        return project;
    }

    public Contractor getContractor() {
        return contractor;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getHours() {
        return hours;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public long getAmountClp() {
        return amountClp;
    }

    public Set<Long> getEntryIds() {
        return entryIds;
    }
}
