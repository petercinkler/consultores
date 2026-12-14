package cl.consultores.timesheet;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import cl.consultores.contractor.Contractor;
import cl.consultores.project.Project;
import cl.consultores.user.AppUser;

/**
 * A contractor's week (Monday to Sunday). All the rules live here, so they are tested without a
 * database:
 * <ul>
 * <li>Only DRAFT and REJECTED weeks can be edited; saving a REJECTED week makes it a DRAFT again.</li>
 * <li>Hours are quarter-hour steps, at most 24 per day across all projects, only on assigned projects
 * and only on days of this week.</li>
 * <li>Submitting opens one review per project. The week becomes APPROVED when every review is
 * approved, REJECTED as soon as one is rejected.</li>
 * </ul>
 */
@Entity
@Table(name = "timesheet")
public class Timesheet {

    private static final BigDecimal MAX_HOURS_PER_DAY = new BigDecimal("24");
    private static final BigDecimal QUARTERS = new BigDecimal("4");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contractor_id")
    private Contractor contractor;

    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TimesheetStatus status = TimesheetStatus.DRAFT;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @OneToMany(mappedBy = "timesheet", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TimeEntry> entries = new ArrayList<>();

    @OneToMany(mappedBy = "timesheet", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TimesheetReview> reviews = new ArrayList<>();

    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Timesheet() {
    }

    public Timesheet(Contractor contractor, LocalDate weekStart) {
        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new TimesheetRuleException("timesheet.week-start", "Weeks start on Monday, not " + weekStart);
        }
        this.contractor = contractor;
        this.weekStart = weekStart;
    }

    public boolean isEditable() {
        return status == TimesheetStatus.DRAFT || status == TimesheetStatus.REJECTED;
    }

    public LocalDate weekEnd() {
        return weekStart.plusDays(6);
    }

    /** A cell of the grid as sent by the client. Zero hours means "empty". */
    public record Cell(Project project, LocalDate date, BigDecimal hours) {
    }

    /**
     * Replaces the week's hours with {@code cells}, updating rows in place (the table has a unique
     * key on project and day, and Hibernate inserts before it deletes).
     *
     * @param assignedProjectIds projects the contractor may log hours on
     */
    public void replaceEntries(List<Cell> cells, Set<Long> assignedProjectIds) {
        requireEditable();
        Map<Key, Cell> wanted = new HashMap<>();
        Map<LocalDate, BigDecimal> perDay = new HashMap<>();
        for (Cell cell : cells) {
            if (cell.hours() == null || cell.hours().signum() == 0) {
                continue;
            }
            validate(cell, assignedProjectIds);
            if (wanted.put(new Key(cell.project().getId(), cell.date()), cell) != null) {
                throw new TimesheetRuleException("timesheet.duplicate-cell",
                        "Two values for project " + cell.project().getId() + " on " + cell.date());
            }
            BigDecimal day = perDay.merge(cell.date(), cell.hours(), BigDecimal::add);
            if (day.compareTo(MAX_HOURS_PER_DAY) > 0) {
                throw new TimesheetRuleException("timesheet.day-over-24", "More than 24 h on " + cell.date());
            }
        }

        entries.removeIf(entry -> !wanted.containsKey(Key.of(entry)));
        for (TimeEntry entry : entries) {
            entry.setHours(wanted.remove(Key.of(entry)).hours());
        }
        wanted.values().forEach(cell -> entries.add(new TimeEntry(this, cell.project(), cell.date(), cell.hours())));

        if (status == TimesheetStatus.REJECTED) {
            status = TimesheetStatus.DRAFT; // reviews (and their comments) stay visible until resubmission
        }
        changed();
    }

    public void submit(Instant now) {
        requireEditable();
        if (entries.isEmpty()) {
            throw new TimesheetRuleException("timesheet.empty", "Cannot submit a week without hours");
        }
        // Compare by id: an association may hold a Hibernate proxy rather than the loaded instance.
        Map<Long, Project> projects = new LinkedHashMap<>();
        entries.forEach(entry -> projects.putIfAbsent(entry.getProject().getId(), entry.getProject()));

        reviews.removeIf(review -> !projects.containsKey(review.getProject().getId()));
        for (TimesheetReview review : reviews) {
            review.reopen();
            projects.remove(review.getProject().getId());
        }
        projects.values().forEach(project -> reviews.add(new TimesheetReview(this, project)));

        status = TimesheetStatus.SUBMITTED;
        submittedAt = now;
        changed();
    }

    /** The manager's decision on one project's part; the week's status follows from all parts. */
    public void decide(TimesheetReview review, boolean approve, String comment, AppUser decider, Instant now) {
        if (!reviews.contains(review)) {
            throw new IllegalArgumentException("Review does not belong to this timesheet");
        }
        if (status != TimesheetStatus.SUBMITTED || review.getStatus() != ReviewStatus.PENDING) {
            throw new TimesheetRuleException("timesheet.review-closed", "This review was already decided");
        }
        if (!approve && (comment == null || comment.isBlank())) {
            throw new TimesheetRuleException("timesheet.comment-required", "A rejection needs a comment");
        }
        review.decide(approve ? ReviewStatus.APPROVED : ReviewStatus.REJECTED,
                comment == null || comment.isBlank() ? null : comment.trim(), decider, now);

        if (reviews.stream().anyMatch(r -> r.getStatus() == ReviewStatus.REJECTED)) {
            status = TimesheetStatus.REJECTED;
        } else if (reviews.stream().allMatch(r -> r.getStatus() == ReviewStatus.APPROVED)) {
            status = TimesheetStatus.APPROVED;
        }
        changed();
    }

    /**
     * Dirties this row on every change. Hibernate only bumps {@code @Version} when the parent row
     * changes, and editing hours touches only {@code time_entry} rows: without this, two tabs could
     * overwrite each other's hours silently.
     */
    private void changed() {
        updatedAt = Instant.now();
    }

    public BigDecimal totalHours() {
        return entries.stream().map(TimeEntry::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal hoursOn(long projectId) {
        return entries.stream()
                .filter(entry -> entry.getProject().getId() == projectId)
                .map(TimeEntry::getHours)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void requireEditable() {
        if (!isEditable()) {
            throw new TimesheetRuleException("timesheet.not-editable",
                    "A " + status + " week can no longer be changed");
        }
    }

    private void validate(Cell cell, Set<Long> assignedProjectIds) {
        Objects.requireNonNull(cell.project(), "project");
        if (cell.date().isBefore(weekStart) || cell.date().isAfter(weekEnd())) {
            throw new TimesheetRuleException("timesheet.date-outside-week", cell.date() + " is not in this week");
        }
        if (!assignedProjectIds.contains(cell.project().getId())) {
            throw new TimesheetRuleException("timesheet.project-not-assigned",
                    "Not assigned to project " + cell.project().getId());
        }
        BigDecimal hours = cell.hours();
        if (hours.signum() < 0 || hours.compareTo(MAX_HOURS_PER_DAY) > 0
                || hours.multiply(QUARTERS).stripTrailingZeros().scale() > 0) {
            throw new TimesheetRuleException("timesheet.hours-invalid",
                    "Hours must be quarter-hour steps between 0 and 24, not " + hours);
        }
    }

    private record Key(Long projectId, LocalDate date) {
        static Key of(TimeEntry entry) {
            return new Key(entry.getProject().getId(), entry.getWorkDate());
        }
    }

    public Long getId() {
        return id;
    }

    public Contractor getContractor() {
        return contractor;
    }

    public LocalDate getWeekStart() {
        return weekStart;
    }

    public TimesheetStatus getStatus() {
        return status;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public List<TimeEntry> getEntries() {
        return entries;
    }

    public List<TimesheetReview> getReviews() {
        return reviews;
    }

    public long getVersion() {
        return version;
    }
}
