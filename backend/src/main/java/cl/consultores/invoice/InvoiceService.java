package cl.consultores.invoice;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.consultores.client.Client;
import cl.consultores.client.ClientRepository;
import cl.consultores.contractor.Contractor;
import cl.consultores.contractor.ContractorService;
import cl.consultores.invoice.InvoiceCalculator.InvoiceTotals;
import cl.consultores.invoice.InvoiceViews.BillableGroup;
import cl.consultores.invoice.InvoiceViews.ClientOption;
import cl.consultores.invoice.InvoiceViews.ContractorDocument;
import cl.consultores.invoice.InvoiceViews.DraftRequest;
import cl.consultores.invoice.InvoiceViews.InvoiceDetail;
import cl.consultores.invoice.InvoiceViews.InvoiceSummary;
import cl.consultores.invoice.InvoiceViews.LineRequest;
import cl.consultores.invoice.InvoiceViews.OverlappingInvoice;
import cl.consultores.invoice.InvoiceViews.PageResponse;
import cl.consultores.invoice.InvoiceViews.Preview;
import cl.consultores.invoice.InvoiceViews.PreviewLine;
import cl.consultores.project.Project;
import cl.consultores.project.ProjectRepository;
import cl.consultores.shared.chile.ChileTime;
import cl.consultores.shared.web.BadRequestException;
import cl.consultores.shared.web.BusinessRuleException;
import cl.consultores.shared.web.ConflictException;
import cl.consultores.shared.web.NotFoundException;
import cl.consultores.shared.web.Versions;
import cl.consultores.sii.SiiDocument;
import cl.consultores.sii.SiiDteGateway;
import cl.consultores.sii.SiiSubmission;
import cl.consultores.tax.TaxKind;
import cl.consultores.tax.TaxRateService;
import cl.consultores.timesheet.TimeEntry;
import cl.consultores.uf.UfService;
import cl.consultores.user.AppUser;
import cl.consultores.user.AppUserRepository;
import cl.consultores.user.Role;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Subquery;

/**
 * Invoicing for managers and admins. An admin may invoice any approved hours; a manager only hours
 * on projects they lead, and sees only invoices whose every line is on such a project. Anything
 * outside that scope answers 404, as for approvals.
 */
@Service
@Transactional
public class InvoiceService {

    private final InvoiceRepository invoices;
    private final BillableEntryRepository billable;
    private final ClientRepository clients;
    private final ProjectRepository projects;
    private final AppUserRepository users;
    private final ContractorService contractors;
    private final TaxRateService taxRates;
    private final UfService uf;
    private final SiiDteGateway sii;
    private final Clock clock;

    InvoiceService(InvoiceRepository invoices, BillableEntryRepository billable, ClientRepository clients,
            ProjectRepository projects, AppUserRepository users, ContractorService contractors,
            TaxRateService taxRates, UfService uf, SiiDteGateway sii, Clock clock) {
        this.invoices = invoices;
        this.billable = billable;
        this.clients = clients;
        this.projects = projects;
        this.users = users;
        this.contractors = contractors;
        this.taxRates = taxRates;
        this.uf = uf;
        this.sii = sii;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ClientOption> clients(long userId) {
        Scope scope = scope(userId);
        List<Client> visible = scope.admin() ? clients.findAll() : projects.findClientsManagedBy(userId);
        return visible.stream()
                .sorted(Comparator.comparing(Client::getRazonSocial))
                .map(ClientOption::of)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BillableGroup> billable(long userId, long clientId, LocalDate from, LocalDate to) {
        Scope scope = scope(userId);
        checkPeriod(from, to);
        visibleClient(scope, clientId);
        return groups(scope, clientId, from, to).values().stream().map(Group::view).toList();
    }

    @Transactional(readOnly = true)
    public List<OverlappingInvoice> overlapping(long userId, long clientId, LocalDate from, LocalDate to) {
        Scope scope = scope(userId);
        checkPeriod(from, to);
        visibleClient(scope, clientId);
        return invoices.findOverlapping(clientId, from, to).stream().map(OverlappingInvoice::of).toList();
    }

    @Transactional(readOnly = true)
    public Preview preview(long userId, DraftRequest request) {
        Draft draft = draft(scope(userId), request);
        List<PreviewLine> lines = new ArrayList<>();
        for (int i = 0; i < draft.totals().lines().size(); i++) {
            LineRequest line = request.lines().get(i);
            var amount = draft.totals().lines().get(i);
            lines.add(new PreviewLine(line.projectId(), line.contractorId(), amount.line().description(),
                    amount.line().hours(), amount.line().rate(), amount.amountInCurrency(), amount.amountClp()));
        }
        InvoiceTotals t = draft.totals();
        return new Preview(t.documentType(), t.currency(), draft.issueDate(), draft.ufDate(), t.ufValue(),
                t.taxPercent(), lines, t.subtotalInCurrency(), t.subtotalClp(), t.iva(), t.retencion(), t.total(),
                t.payable());
    }

    /**
     * Issues the invoice and sends it to the (simulated) SII. Two users billing the same hours at the
     * same moment: the unique index on {@code invoice_line_entry.time_entry_id} lets one win, and the
     * other gets a 409.
     */
    public InvoiceDetail issue(long userId, DraftRequest request) {
        Scope scope = scope(userId);
        Draft draft = draft(scope, request);
        InvoiceTotals totals = draft.totals();

        List<InvoiceLine> lines = new ArrayList<>();
        for (int i = 0; i < totals.lines().size(); i++) {
            LineRequest line = request.lines().get(i);
            Group group = draft.groups().get(new GroupKey(line.projectId(), line.contractorId()));
            var amount = totals.lines().get(i);
            lines.add(new InvoiceLine(group.project(), group.contractor(), amount.line().description(),
                    amount.line().hours(), amount.line().rate(), amount.amountInCurrency(), amount.amountClp(),
                    group.entryIds()));
        }

        long number = invoices.nextNumber();
        Invoice invoice = new Invoice(number, draft.client(), request.periodFrom(), request.periodTo(),
                draft.issueDate(), draft.ufDate(), totals, lines, scope.user(), clock.instant());
        // A mock gateway, so sending before the insert commits is harmless. A real one would go
        // through an outbox, so a failed insert never leaves a document at SII.
        SiiSubmission submission = sii.send(new SiiDocument(number, totals.documentType(),
                draft.client().getRut(), draft.issueDate(), totals.total()));
        invoice.sent(submission);
        try {
            invoices.saveAndFlush(invoice);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("invoice.hours-taken", "Some of these hours were invoiced meanwhile");
        }
        return InvoiceDetail.of(invoice);
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceSummary> list(long userId, Long clientId, InvoiceStatus status, LocalDate from,
            LocalDate to, int page, int size) {
        Scope scope = scope(userId);
        Specification<Invoice> spec = (root, query, cb) -> {
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                root.fetch("client", JoinType.INNER);
            }
            return cb.conjunction();
        };
        if (!scope.admin()) {
            spec = spec.and(onlyManagedBy(userId));
        }
        if (clientId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("client").get("id"), clientId));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (from != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("periodTo"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("periodFrom"), to));
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0),
                Math.clamp(size, 1, 100), Sort.by(Sort.Order.desc("issueDate"), Sort.Order.desc("number")));
        return PageResponse.of(invoices.findAll(spec, pageable), InvoiceSummary::of);
    }

    @Transactional(readOnly = true)
    public InvoiceDetail detail(long userId, long id) {
        return InvoiceDetail.of(visibleInvoice(scope(userId), id));
    }

    public InvoiceDetail pay(long userId, long id, Long version, LocalDate paidOn) {
        Invoice invoice = visibleInvoice(scope(userId), id);
        Versions.check(version, invoice.getVersion());
        invoice.markPaid(paidOn, ChileTime.today(clock));
        return InvoiceDetail.of(invoices.saveAndFlush(invoice));
    }

    public InvoiceDetail voidInvoice(long userId, long id, Long version, String reason) {
        Invoice invoice = visibleInvoice(scope(userId), id);
        Versions.check(version, invoice.getVersion());
        invoice.voidIt(reason.trim(), clock.instant());
        return InvoiceDetail.of(invoices.saveAndFlush(invoice));
    }

    /** A contractor's own documents: invoices with at least one of their lines, showing only those lines. */
    @Transactional(readOnly = true)
    public List<ContractorDocument> documentsOf(long userId) {
        Contractor me = contractors.byUser(userId);
        return invoices.findForContractor(me.getId()).stream().map(i -> {
            List<InvoiceLine> mine = i.getLines().stream()
                    .filter(l -> l.getContractor().getId().equals(me.getId()))
                    .toList();
            BigDecimal hours = mine.stream().map(InvoiceLine::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
            long amount = mine.stream().mapToLong(InvoiceLine::getAmountClp).sum();
            List<String> projectNames = mine.stream().map(l -> l.getProject().getName()).distinct().toList();
            return new ContractorDocument(i.getId(), i.getNumber(), i.getClient().getRazonSocial(),
                    i.getClient().getRut().normalized(), i.getDocumentType(), i.getCurrency(), i.getIssueDate(),
                    i.getPeriodFrom(), i.getPeriodTo(), i.getStatus(), i.getSiiStatus(), hours, amount, projectNames);
        }).toList();
    }

    // --- drafts ---------------------------------------------------------------------------------

    private Draft draft(Scope scope, DraftRequest request) {
        checkPeriod(request.periodFrom(), request.periodTo());
        Client client = visibleClient(scope, request.clientId());
        Map<GroupKey, Group> groups = groups(scope, client.getId(), request.periodFrom(), request.periodTo());

        Set<GroupKey> seen = new HashSet<>();
        List<InvoiceCalculator.Line> lines = new ArrayList<>();
        for (LineRequest line : request.lines()) {
            GroupKey key = new GroupKey(line.projectId(), line.contractorId());
            if (!seen.add(key)) {
                throw new BusinessRuleException("invoice.line-duplicate",
                        "Project " + key.projectId() + " and contractor " + key.contractorId() + " appear twice");
            }
            Group group = groups.get(key);
            if (group == null) {
                throw new BusinessRuleException("invoice.hours-not-billable",
                        "No approved, unbilled hours for project " + key.projectId() + " and contractor "
                                + key.contractorId() + " in that period");
            }
            if (line.hours().multiply(BigDecimal.valueOf(4)).stripTrailingZeros().scale() > 0) {
                throw new BusinessRuleException("invoice.hours-invalid", "Hours go in quarter-hour steps");
            }
            if (line.hours().compareTo(group.hours()) > 0) {
                throw new BusinessRuleException("invoice.hours-exceed",
                        "Billing " + line.hours() + " h, but only " + group.hours() + " h were approved");
            }
            lines.add(new InvoiceCalculator.Line(line.description().trim(), line.hours(), line.rate()));
        }

        LocalDate issueDate = ChileTime.today(clock);
        LocalDate ufDate = null;
        BigDecimal ufValue = null;
        if (request.currency() == InvoiceCurrency.UF) {
            if (request.ufDate() == null) {
                throw new BadRequestException("invoice.uf-date-required", "A UF invoice needs the UF date");
            }
            ufDate = request.ufDate();
            ufValue = uf.valueOn(ufDate).getValue();
        }
        TaxKind kind = request.documentType() == DocumentType.FACTURA ? TaxKind.IVA : TaxKind.RETENCION_HONORARIOS;
        BigDecimal taxPercent = taxRates.percentOn(kind, issueDate);

        InvoiceTotals totals = InvoiceCalculator.calculate(new InvoiceCalculator.Input(request.documentType(),
                request.currency(), ufValue, taxPercent, lines));
        return new Draft(client, issueDate, ufDate, totals, groups);
    }

    private Map<GroupKey, Group> groups(Scope scope, long clientId, LocalDate from, LocalDate to) {
        List<TimeEntry> entries = billable.findBillable(clientId, from, to, scope.admin(), scope.user().getId());
        Map<GroupKey, List<TimeEntry>> byKey = entries.stream().collect(Collectors.groupingBy(
                e -> new GroupKey(e.getProject().getId(), e.getTimesheet().getContractor().getId()),
                LinkedHashMap::new, Collectors.toList()));
        Map<GroupKey, Group> groups = new LinkedHashMap<>();
        byKey.forEach((key, list) -> groups.put(key, Group.of(list)));
        return groups;
    }

    private static void checkPeriod(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new BadRequestException("invoice.period-invalid", "The period must start before it ends");
        }
    }

    // --- scope ----------------------------------------------------------------------------------

    private record Scope(AppUser user) {

        boolean admin() {
            return user.getRole() == Role.ADMIN;
        }
    }

    private Scope scope(long userId) {
        return new Scope(users.findById(userId).orElseThrow());
    }

    private Client visibleClient(Scope scope, long clientId) {
        boolean visible = scope.admin()
                ? clients.existsById(clientId)
                : projects.findClientsManagedBy(scope.user().getId()).stream().anyMatch(c -> c.getId() == clientId);
        if (!visible) {
            throw new NotFoundException("client.not-found", "No client " + clientId);
        }
        return clients.findById(clientId).orElseThrow();
    }

    private Invoice visibleInvoice(Scope scope, long id) {
        return invoices.findDetail(id)
                .filter(i -> scope.admin()
                        || i.getLines().stream().allMatch(l -> l.getProject().isManagedBy(scope.user().getId())))
                .orElseThrow(() -> new NotFoundException("invoice.not-found", "No invoice " + id));
    }

    /** No line on a project led by someone else. */
    private static Specification<Invoice> onlyManagedBy(long managerId) {
        return (root, query, cb) -> {
            Subquery<Long> foreign = query.subquery(Long.class);
            var line = foreign.from(InvoiceLine.class);
            foreign.select(line.get("id")).where(
                    cb.equal(line.get("invoice"), root),
                    cb.notEqual(line.get("project").get("manager").get("id"), managerId));
            return cb.not(cb.exists(foreign));
        };
    }

    // --- helpers --------------------------------------------------------------------------------

    private record GroupKey(Long projectId, Long contractorId) {
    }

    private record Group(Project project, Contractor contractor, BigDecimal hours,
            Set<Long> entryIds, LocalDate first, LocalDate last) {

        static Group of(List<TimeEntry> entries) {
            TimeEntry any = entries.getFirst();
            BigDecimal hours = entries.stream().map(TimeEntry::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
            Set<Long> ids = entries.stream().map(TimeEntry::getId).collect(Collectors.toSet());
            LocalDate first = entries.stream().map(TimeEntry::getWorkDate).min(LocalDate::compareTo).orElseThrow();
            LocalDate last = entries.stream().map(TimeEntry::getWorkDate).max(LocalDate::compareTo).orElseThrow();
            return new Group(any.getProject(), any.getTimesheet().getContractor(), hours, ids, first, last);
        }

        BillableGroup view() {
            return new BillableGroup(project.getId(), project.getName(), contractor.getId(),
                    contractor.getUser().getDisplayName(), hours, entryIds.size(), first, last,
                    contractor.getHourlyRate(), contractor.getRateCurrency());
        }
    }

    private record Draft(Client client, LocalDate issueDate, LocalDate ufDate, InvoiceTotals totals,
            Map<GroupKey, Group> groups) {
    }
}
