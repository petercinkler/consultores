package cl.consultores.dashboard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.consultores.shared.chile.ChileTime;
import cl.consultores.shared.security.CurrentUser;
import cl.consultores.uf.UfService;
import cl.consultores.uf.UfUnavailableException;
import cl.consultores.uf.UfValue;

/**
 * The home page's figures for the signed-in user, read straight from the tables: each role gets
 * only its own block. Contractors: this week and their last document. Managers: weeks waiting for
 * them and the approved hours of their projects not yet invoiced. Admins: those hours for all
 * projects.
 */
@Service
public class DashboardService {

    private final JdbcClient jdbc;
    private final UfService uf;
    private final Clock clock;

    DashboardService(JdbcClient jdbc, UfService uf, Clock clock) {
        this.jdbc = jdbc;
        this.uf = uf;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        long userId = CurrentUser.id();
        LocalDate today = ChileTime.today(clock);
        boolean admin = CurrentUser.hasRole("ADMIN");
        boolean manager = CurrentUser.hasRole("MANAGER");
        return new Dashboard(today,
                CurrentUser.hasRole("CONTRACTOR") ? contractor(userId, today).orElse(null) : null,
                manager || admin ? invoicing(userId, today, admin, manager) : null);
    }

    private Optional<ContractorFigures> contractor(long userId, LocalDate today) {
        Optional<Long> contractorId = jdbc.sql("select id from contractor where user_id = ?")
                .param(userId).query(Long.class).optional();
        if (contractorId.isEmpty()) {
            return Optional.empty();
        }
        long id = contractorId.get();
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        record Week(String status, BigDecimal hours) {
        }
        Optional<Week> week = jdbc.sql("""
                select t.status, coalesce(sum(e.hours), 0) as hours
                from timesheet t left join time_entry e on e.timesheet_id = t.id
                where t.contractor_id = ? and t.week_start = ?
                group by t.status
                """).params(id, monday).query(Week.class).optional();
        int awaiting = jdbc.sql("select count(*) from timesheet where contractor_id = ? and status = 'SUBMITTED'")
                .param(id).query(Integer.class).single();
        Optional<LastDocument> last = jdbc.sql("""
                select i.id, i.number, i.document_type, i.issue_date, i.status, i.sii_status,
                       sum(l.amount_clp) as amount_clp
                from invoice i join invoice_line l on l.invoice_id = i.id
                where l.contractor_id = ?
                group by i.id
                order by i.issued_at desc, i.id desc
                limit 1
                """).param(id).query(LastDocument.class).optional();
        return Optional.of(new ContractorFigures(monday, week.map(Week::hours).orElse(BigDecimal.ZERO),
                week.map(Week::status).orElse(null), awaiting, last.orElse(null)));
    }

    private InvoicingFigures invoicing(long userId, LocalDate today, boolean allProjects, boolean manager) {
        Integer toApprove = manager ? jdbc.sql("""
                select count(distinct r.timesheet_id)
                from timesheet_review r
                join timesheet t on t.id = r.timesheet_id
                join project p on p.id = r.project_id
                where r.status = 'PENDING' and t.status = 'SUBMITTED' and p.manager_id = ?
                """).param(userId).query(Integer.class).single() : null;

        record Unbilled(String rateCurrency, BigDecimal hours, BigDecimal amount) {
        }
        List<Unbilled> unbilled = jdbc.sql("""
                select k.rate_currency, sum(e.hours) as hours, sum(e.hours * k.hourly_rate) as amount
                from time_entry e
                join timesheet t on t.id = e.timesheet_id
                join contractor k on k.id = t.contractor_id
                join project p on p.id = e.project_id
                where t.status = 'APPROVED'
                  and (:all or p.manager_id = :userId)
                  and not exists (select 1 from invoice_line_entry x where x.time_entry_id = e.id)
                group by k.rate_currency
                """).param("all", allProjects).param("userId", userId).query(Unbilled.class).list();

        BigDecimal hours = unbilled.stream().map(Unbilled::hours).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal clp = BigDecimal.ZERO;
        LocalDate ufDate = null;
        for (Unbilled row : unbilled) {
            if ("UF".equals(row.rateCurrency())) {
                try {
                    UfValue value = uf.valueOn(today);
                    clp = clp.add(row.amount().multiply(value.getValue()));
                    ufDate = value.getDate();
                } catch (UfUnavailableException e) {
                    // Without a UF value the UF-priced hours cannot be put in pesos: say so, don't guess.
                    return new InvoicingFigures(toApprove, hours, null, null);
                }
            } else {
                clp = clp.add(row.amount());
            }
        }
        return new InvoicingFigures(toApprove, hours, clp.setScale(0, RoundingMode.HALF_UP).longValueExact(), ufDate);
    }

    /** Blocks the user's roles don't call for are null. */
    public record Dashboard(LocalDate today, ContractorFigures contractor, InvoicingFigures invoicing) {
    }

    /** {@code weekStatus} is null when this week's timesheet doesn't exist yet. */
    public record ContractorFigures(LocalDate weekStart, BigDecimal hoursThisWeek, String weekStatus,
            int weeksAwaitingApproval, LastDocument lastDocument) {
    }

    /** {@code amountClp} is the contractor's own lines, not the whole invoice. */
    public record LastDocument(long id, long number, String documentType, LocalDate issueDate, String status,
            String siiStatus, long amountClp) {
    }

    /**
     * {@code weeksToApprove} is null for admins (they don't review weeks). {@code unbilledClp} is an
     * estimate at the contractors' current rates, UF rates at today's UF ({@code ufDate}); null when
     * no UF value is known.
     */
    public record InvoicingFigures(Integer weeksToApprove, BigDecimal unbilledHours, Long unbilledClp, LocalDate ufDate) {
    }
}
