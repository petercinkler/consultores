package cl.consultores.uf;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/uf")
class UfController {

    private final UfService service;

    UfController(UfService service) {
        this.service = service;
    }

    /** {@code GET /api/v1/uf/2026-12-14} */
    @GetMapping("/{date}")
    UfResponse valueOn(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return UfResponse.from(service.valueOn(date));
    }

    public record UfResponse(LocalDate date, BigDecimal value, UfSource source) {

        public static UfResponse from(UfValue value) {
            return new UfResponse(value.getDate(), value.getValue(), value.getSource());
        }
    }
}
