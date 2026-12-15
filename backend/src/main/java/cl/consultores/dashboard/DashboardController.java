package cl.consultores.dashboard;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.consultores.dashboard.DashboardService.Dashboard;

/** The home page's figures for the signed-in user; any role. */
@RestController
@RequestMapping("/api/v1/dashboard")
class DashboardController {

    private final DashboardService service;

    DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping
    Dashboard dashboard() {
        return service.dashboard();
    }
}
