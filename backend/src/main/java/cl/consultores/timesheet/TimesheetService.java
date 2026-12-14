package cl.consultores.timesheet;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.consultores.contractor.Contractor;
import cl.consultores.contractor.ContractorService;
import cl.consultores.project.Project;
import cl.consultores.project.ProjectRepository;
import cl.consultores.shared.chile.ChileTime;
import cl.consultores.shared.web.Versions;
import cl.consultores.timesheet.TimesheetViews.Cell;
import cl.consultores.timesheet.TimesheetViews.ProjectRow;
import cl.consultores.timesheet.TimesheetViews.Review;
import cl.consultores.timesheet.TimesheetViews.Week;
import cl.consultores.timesheet.TimesheetViews.WeekSummary;

/** A contractor's own weeks. Every method is scoped to the signed-in contractor. */
@Service
@Transactional
public class TimesheetService {

    private static final int HISTORY_WEEKS = 26;

    private final TimesheetRepository timesheets;
    private final ProjectRepository projects;
    private final ContractorService contractors;
    private final Clock clock;

    TimesheetService(TimesheetRepository timesheets, ProjectRepository projects, ContractorService contractors,
            Clock clock) {
        this.timesheets = timesheets;
        this.projects = projects;
        this.contractors = contractors;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<WeekSummary> history(long userId) {
        Contractor me = contractors.byUser(userId);
        return timesheets.findByContractorIdOrderByWeekStartDesc(me.getId(), Limit.of(HISTORY_WEEKS)).stream()
                .map(t -> new WeekSummary(t.getWeekStart(), t.getStatus(), t.totalHours()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Week week(long userId, LocalDate weekStart) {
        checkWeek(weekStart);
        Contractor me = contractors.byUser(userId);
        return timesheets.findByContractorIdAndWeekStart(me.getId(), weekStart)
                .map(t -> view(t, me))
                .orElseGet(() -> new Week(weekStart, null, TimesheetStatus.DRAFT, true, null, null,
                        rows(me, List.of()), List.of(), List.of()));
    }

    public Week save(long userId, LocalDate weekStart, Long version, List<Cell> cells) {
        checkWeek(weekStart);
        Contractor me = contractors.byUser(userId);
        Timesheet sheet = timesheets.findByContractorIdAndWeekStart(me.getId(), weekStart)
                .orElseGet(() -> new Timesheet(me, weekStart));
        if (sheet.getId() != null) { // a week's first save creates it, so there is no version to send yet
            Versions.check(version, sheet.getVersion());
        }

        Map<Long, Project> allowed = allowedProjects(me, sheet);
        List<Timesheet.Cell> domainCells = cells.stream()
                .map(c -> new Timesheet.Cell(projectOrReject(allowed, c.projectId()), c.date(), c.hours()))
                .toList();
        sheet.replaceEntries(domainCells, allowed.keySet());
        return view(timesheets.saveAndFlush(sheet), me);
    }

    public Week submit(long userId, LocalDate weekStart, Long version) {
        checkWeek(weekStart);
        Contractor me = contractors.byUser(userId);
        Timesheet sheet = timesheets.findByContractorIdAndWeekStart(me.getId(), weekStart)
                .orElseThrow(() -> new TimesheetRuleException("timesheet.empty", "Nothing saved for " + weekStart));
        Versions.check(version, sheet.getVersion());
        sheet.submit(clock.instant());
        return view(timesheets.saveAndFlush(sheet), me);
    }

    /** Monday, and not beyond next week: hours are logged for work done, not planned. */
    private void checkWeek(LocalDate weekStart) {
        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new TimesheetRuleException("timesheet.week-start", "Weeks start on Monday, not " + weekStart);
        }
        LocalDate nextWeek = ChileTime.today(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .plusWeeks(1);
        if (weekStart.isAfter(nextWeek)) {
            throw new TimesheetRuleException("timesheet.week-future", "Too far ahead: " + weekStart);
        }
    }

    /** Active assignments, plus projects already used this week (so a closed project's hours stay editable). */
    private Map<Long, Project> allowedProjects(Contractor me, Timesheet sheet) {
        Map<Long, Project> allowed = new LinkedHashMap<>();
        projects.findActiveForContractor(me.getId()).forEach(p -> allowed.put(p.getId(), p));
        sheet.getEntries().forEach(e -> allowed.putIfAbsent(e.getProject().getId(), e.getProject()));
        return allowed;
    }

    private static Project projectOrReject(Map<Long, Project> allowed, Long projectId) {
        Project project = allowed.get(projectId);
        if (project == null) {
            throw new TimesheetRuleException("timesheet.project-not-assigned", "Not assigned to project " + projectId);
        }
        return project;
    }

    private Week view(Timesheet sheet, Contractor me) {
        List<Cell> cells = sheet.getEntries().stream().map(Cell::of).sorted(Cell.ORDER).toList();
        List<Review> reviews = sheet.getReviews().stream().map(Review::of)
                .sorted(Comparator.comparing(Review::projectName)).toList();
        return new Week(sheet.getWeekStart(), sheet.getId(), sheet.getStatus(), sheet.isEditable(),
                sheet.getVersion(), sheet.getSubmittedAt(), rows(me, sheet.getEntries()), cells, reviews);
    }

    private List<ProjectRow> rows(Contractor me, List<TimeEntry> entries) {
        Map<Long, Project> shown = new LinkedHashMap<>();
        projects.findActiveForContractor(me.getId()).forEach(p -> shown.put(p.getId(), p));
        entries.forEach(e -> shown.putIfAbsent(e.getProject().getId(), e.getProject()));
        return shown.values().stream().map(ProjectRow::of).toList();
    }
}
