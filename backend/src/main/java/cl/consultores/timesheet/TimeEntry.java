package cl.consultores.timesheet;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import cl.consultores.project.Project;

/** Hours on one project on one day: one cell of the weekly grid. */
@Entity
@Table(name = "time_entry")
public class TimeEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "timesheet_id")
    private Timesheet timesheet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id")
    private Project project;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal hours;

    protected TimeEntry() {
    }

    TimeEntry(Timesheet timesheet, Project project, LocalDate workDate, BigDecimal hours) {
        this.timesheet = timesheet;
        this.project = project;
        this.workDate = workDate;
        this.hours = hours;
    }

    void setHours(BigDecimal hours) {
        this.hours = hours;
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

    public LocalDate getWorkDate() {
        return workDate;
    }

    public BigDecimal getHours() {
        return hours;
    }
}
