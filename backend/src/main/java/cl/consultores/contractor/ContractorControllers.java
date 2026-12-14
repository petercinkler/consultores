package cl.consultores.contractor;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import cl.consultores.invoice.DocumentType;
import cl.consultores.invoice.InvoiceCurrency;
import cl.consultores.shared.chile.Rut;
import cl.consultores.shared.chile.ValidRut;
import cl.consultores.shared.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

final class ContractorControllers {

    private ContractorControllers() {
    }

    /** Admin: contractors with their logins and agreed rates. */
    @RestController
    @RequestMapping("/api/v1/admin/contractors")
    @PreAuthorize("hasRole('ADMIN')")
    static class Admin {

        private final ContractorService service;

        Admin(ContractorService service) {
            this.service = service;
        }

        @GetMapping
        List<ContractorResponse> list() {
            return service.list();
        }

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        ContractorResponse create(@Valid @RequestBody CreateRequest r) {
            return service.create(r.email(), r.displayName(), r.initialPassword(), Rut.parse(r.rut()),
                    r.documentType(), r.rateCurrency(), r.hourlyRate());
        }

        @PutMapping("/{id}")
        ContractorResponse update(@PathVariable long id, @Valid @RequestBody UpdateRequest r) {
            return service.update(id, r.version(), r.displayName(), r.enabled(), Rut.parse(r.rut()),
                    r.documentType(), r.rateCurrency(), r.hourlyRate());
        }

        record CreateRequest(
                @NotBlank @Email @Size(max = 254) String email,
                @NotBlank @Size(max = 120) String displayName,
                @NotBlank @Size(min = 8, max = 200) String initialPassword,
                @NotBlank @ValidRut String rut,
                @NotNull DocumentType documentType,
                @NotNull InvoiceCurrency rateCurrency,
                @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 4) BigDecimal hourlyRate) {
        }

        record UpdateRequest(
                @NotBlank @Size(max = 120) String displayName,
                boolean enabled,
                @NotBlank @ValidRut String rut,
                @NotNull DocumentType documentType,
                @NotNull InvoiceCurrency rateCurrency,
                @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 4) BigDecimal hourlyRate,
                Long version) {
        }
    }

    /** A contractor's own billing profile. */
    @RestController
    @RequestMapping("/api/v1/me/contractor")
    @PreAuthorize("hasRole('CONTRACTOR')")
    static class Me {

        private final ContractorService service;

        Me(ContractorService service) {
            this.service = service;
        }

        @GetMapping
        ContractorResponse get() {
            return service.profileOf(CurrentUser.id());
        }

        @PutMapping
        ContractorResponse update(@Valid @RequestBody ProfileRequest r) {
            return service.updateOwnProfile(CurrentUser.id(), r.version(), Rut.parse(r.rut()), r.documentType());
        }

        record ProfileRequest(@NotBlank @ValidRut String rut, @NotNull DocumentType documentType, Long version) {
        }
    }
}
