package cl.consultores.timesheet;

import java.time.Instant;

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
import jakarta.persistence.Table;

import cl.consultores.project.Project;
import cl.consultores.user.AppUser;

/** One project's part of a submitted week, decided by that project's manager. */
@Entity
@Table(name = "timesheet_review")
public class TimesheetReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "timesheet_id")
    private Timesheet timesheet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id")
    private Project project;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReviewStatus status = ReviewStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private AppUser decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    private String comment;

    protected TimesheetReview() {
    }

    TimesheetReview(Timesheet timesheet, Project project) {
        this.timesheet = timesheet;
        this.project = project;
    }

    void reopen() {
        status = ReviewStatus.PENDING;
        decidedBy = null;
        decidedAt = null;
        comment = null;
    }

    void decide(ReviewStatus outcome, String comment, AppUser decider, Instant now) {
        this.status = outcome;
        this.comment = comment;
        this.decidedBy = decider;
        this.decidedAt = now;
    }

    public Long getId() {
        return id;
    }

    public Timesheet getTimesheet() {
        return timesheet;
    }

    public Project getProject() {
        return project;
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public AppUser getDecidedBy() {
        return decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public String getComment() {
        return comment;
    }
}
