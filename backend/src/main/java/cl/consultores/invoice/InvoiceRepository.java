package cl.consultores.invoice;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface InvoiceRepository extends JpaRepository<Invoice, Long>, JpaSpecificationExecutor<Invoice> {

    @Query(value = "select nextval('invoice_number_seq')", nativeQuery = true)
    long nextNumber();

    @EntityGraph(attributePaths = { "client", "issuedBy", "lines", "lines.project", "lines.contractor",
            "lines.contractor.user" })
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findDetail(@Param("id") long id);

    /** Invoices of a client, not voided, whose period overlaps [from, to]. */
    @Query("""
            select i from Invoice i
            where i.client.id = :clientId and i.status <> cl.consultores.invoice.InvoiceStatus.VOID
              and i.periodFrom <= :to and i.periodTo >= :from
            order by i.periodFrom
            """)
    List<Invoice> findOverlapping(@Param("clientId") long clientId, @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("select i.id from Invoice i where i.siiStatus = cl.consultores.invoice.SiiStatus.ENVIADO")
    List<Long> findIdsAwaitingSii();

    /** Invoices with at least one line for this contractor, newest first. */
    @EntityGraph(attributePaths = { "client", "lines", "lines.project", "lines.contractor" })
    @Query("""
            select distinct i from Invoice i
            where exists (select 1 from InvoiceLine l where l.invoice = i and l.contractor.id = :contractorId)
            order by i.issueDate desc, i.number desc
            """)
    List<Invoice> findForContractor(@Param("contractorId") long contractorId);
}
