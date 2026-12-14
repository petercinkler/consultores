package cl.consultores.timesheet;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.consultores.shared.web.NotFoundException;
import cl.consultores.timesheet.TimesheetViews.Approval;
import cl.consultores.timesheet.TimesheetViews.ApprovalDetail;
import cl.consultores.timesheet.TimesheetViews.Cell;
import cl.consultores.user.AppUser;
import cl.consultores.user.AppUserRepository;

/** A manager's review queue. A manager only ever sees reviews of projects they manage. */
@Service
@Transactional
public class ApprovalService {

    private final TimesheetReviewRepository reviews;
    private final TimesheetRepository timesheets;
    private final AppUserRepository users;
    private final Clock clock;

    ApprovalService(TimesheetReviewRepository reviews, TimesheetRepository timesheets, AppUserRepository users,
            Clock clock) {
        this.reviews = reviews;
        this.timesheets = timesheets;
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Approval> queue(long managerId, boolean pendingOnly) {
        var statuses = pendingOnly ? EnumSet.of(ReviewStatus.PENDING) : EnumSet.allOf(ReviewStatus.class);
        return reviews.findForManager(managerId, statuses).stream().map(Approval::of).toList();
    }

    @Transactional(readOnly = true)
    public ApprovalDetail detail(long managerId, long reviewId) {
        return detailOf(owned(managerId, reviewId));
    }

    public ApprovalDetail decide(long managerId, long reviewId, boolean approve, String comment) {
        TimesheetReview review = owned(managerId, reviewId);
        Timesheet sheet = timesheets.findForUpdate(review.getTimesheet().getId()).orElseThrow();
        AppUser manager = users.getReferenceById(managerId);
        sheet.decide(review, approve, comment, manager, clock.instant());
        timesheets.saveAndFlush(sheet);
        return detailOf(review);
    }

    /** Someone else's review answers 404, not 403: its existence is none of this manager's business. */
    private TimesheetReview owned(long managerId, long reviewId) {
        return reviews.findById(reviewId)
                .filter(r -> r.getProject().isManagedBy(managerId))
                .orElseThrow(() -> new NotFoundException("review.not-found", "No review " + reviewId));
    }

    private static ApprovalDetail detailOf(TimesheetReview review) {
        Timesheet sheet = review.getTimesheet();
        List<Cell> cells = sheet.getEntries().stream()
                .filter(e -> e.getProject().getId().equals(review.getProject().getId()))
                .map(Cell::of)
                .sorted(Cell.ORDER)
                .toList();
        return new ApprovalDetail(Approval.of(review), review.getComment(),
                review.getDecidedBy() == null ? null : review.getDecidedBy().getDisplayName(), review.getDecidedAt(),
                sheet.getStatus(), cells);
    }
}
