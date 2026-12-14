package cl.consultores.timesheet;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import cl.consultores.project.Project;

/** JSON shapes of the timesheet API. */
public final class TimesheetViews {

    private TimesheetViews() {
    }

    /** The week editor's data. {@code id} and {@code version} are null for a week not saved yet. */
    public record Week(LocalDate weekStart, Long id, TimesheetStatus status, boolean editable, Long version,
            Instant submittedAt, List<ProjectRow> projects, List<Cell> cells, List<Review> reviews) {
    }

    public record ProjectRow(Long id, String name, String clientName) {
        static ProjectRow of(Project p) {
            return new ProjectRow(p.getId(), p.getName(), p.getClient().getRazonSocial());
        }
    }

    public record Cell(Long projectId, LocalDate date, BigDecimal hours) {
        static Cell of(TimeEntry e) {
            return new Cell(e.getProject().getId(), e.getWorkDate(), e.getHours());
        }

        static final Comparator<Cell> ORDER = Comparator.comparing(Cell::projectId).thenComparing(Cell::date);
    }

    public record Review(Long id, Long projectId, String projectName, ReviewStatus status, String comment,
            String decidedBy, Instant decidedAt) {
        static Review of(TimesheetReview r) {
            return new Review(r.getId(), r.getProject().getId(), r.getProject().getName(), r.getStatus(),
                    r.getComment(), r.getDecidedBy() == null ? null : r.getDecidedBy().getDisplayName(),
                    r.getDecidedAt());
        }
    }

    public record WeekSummary(LocalDate weekStart, TimesheetStatus status, BigDecimal totalHours) {
    }

    /** A manager's queue item: one project's part of one contractor's week. */
    public record Approval(Long id, ReviewStatus status, LocalDate weekStart, String contractorName,
            String projectName, String clientName, BigDecimal hours, Instant submittedAt) {
        static Approval of(TimesheetReview r) {
            Timesheet t = r.getTimesheet();
            return new Approval(r.getId(), r.getStatus(), t.getWeekStart(), t.getContractor().getUser().getDisplayName(),
                    r.getProject().getName(), r.getProject().getClient().getRazonSocial(),
                    t.hoursOn(r.getProject().getId()), t.getSubmittedAt());
        }
    }

    public record ApprovalDetail(Approval approval, String comment, String decidedBy, Instant decidedAt,
            TimesheetStatus timesheetStatus, List<Cell> cells) {
    }
}
