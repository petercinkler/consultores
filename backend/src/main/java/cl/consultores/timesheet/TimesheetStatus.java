package cl.consultores.timesheet;

public enum TimesheetStatus {
    /** Being filled in by the contractor. */
    DRAFT,
    /** Waiting for the managers of its projects. */
    SUBMITTED,
    /** Every project review approved: the hours can be invoiced. */
    APPROVED,
    /** At least one review rejected: back to the contractor, with comments. */
    REJECTED
}
