package cl.consultores.timesheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.consultores.shared.security.CurrentUser;
import cl.consultores.timesheet.TimesheetViews.Approval;
import cl.consultores.timesheet.TimesheetViews.ApprovalDetail;
import cl.consultores.timesheet.TimesheetViews.Cell;
import cl.consultores.timesheet.TimesheetViews.Week;
import cl.consultores.timesheet.TimesheetViews.WeekSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

final class TimesheetControllers {

    private TimesheetControllers() {
    }

    @RestController
    @RequestMapping("/api/v1/timesheets")
    @PreAuthorize("hasRole('CONTRACTOR')")
    static class Mine {

        private final TimesheetService service;

        Mine(TimesheetService service) {
            this.service = service;
        }

        @GetMapping
        List<WeekSummary> history() {
            return service.history(CurrentUser.id());
        }

        @GetMapping("/{weekStart}")
        Week week(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
            return service.week(CurrentUser.id(), weekStart);
        }

        @PutMapping("/{weekStart}")
        Week save(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
                @Valid @RequestBody SaveRequest request) {
            List<Cell> cells = request.cells().stream()
                    .map(c -> new Cell(c.projectId(), c.date(), c.hours()))
                    .toList();
            return service.save(CurrentUser.id(), weekStart, request.version(), cells);
        }

        @PostMapping("/{weekStart}/submit")
        Week submit(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
                @RequestBody(required = false) VersionRequest request) {
            return service.submit(CurrentUser.id(), weekStart, request == null ? null : request.version());
        }

        record SaveRequest(@NotNull @Size(max = 500) List<@Valid CellRequest> cells, Long version) {
        }

        record CellRequest(@NotNull Long projectId, @NotNull LocalDate date,
                @NotNull @DecimalMin("0") @DecimalMax("24") BigDecimal hours) {
        }

        record VersionRequest(Long version) {
        }
    }

    @RestController
    @RequestMapping("/api/v1/approvals")
    @PreAuthorize("hasRole('MANAGER')")
    static class Approvals {

        private final ApprovalService service;

        Approvals(ApprovalService service) {
            this.service = service;
        }

        /** {@code ?status=pending} (default) or {@code ?status=all} for the history. */
        @GetMapping
        List<Approval> queue(@RequestParam(defaultValue = "pending") String status) {
            return service.queue(CurrentUser.id(), !"all".equalsIgnoreCase(status));
        }

        @GetMapping("/{id}")
        ApprovalDetail detail(@PathVariable long id) {
            return service.detail(CurrentUser.id(), id);
        }

        @PostMapping("/{id}/approve")
        ApprovalDetail approve(@PathVariable long id) {
            return service.decide(CurrentUser.id(), id, true, null);
        }

        @PostMapping("/{id}/reject")
        ApprovalDetail reject(@PathVariable long id, @Valid @RequestBody RejectRequest request) {
            return service.decide(CurrentUser.id(), id, false, request.comment());
        }

        record RejectRequest(@NotBlank @Size(max = 500) String comment) {
        }
    }
}
