package cl.consultores.invoice;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import cl.consultores.invoice.InvoiceViews.BillableGroup;
import cl.consultores.invoice.InvoiceViews.ClientOption;
import cl.consultores.invoice.InvoiceViews.ContractorDocument;
import cl.consultores.invoice.InvoiceViews.DraftRequest;
import cl.consultores.invoice.InvoiceViews.InvoiceDetail;
import cl.consultores.invoice.InvoiceViews.InvoiceSummary;
import cl.consultores.invoice.InvoiceViews.OverlappingInvoice;
import cl.consultores.invoice.InvoiceViews.PageResponse;
import cl.consultores.invoice.InvoiceViews.PayRequest;
import cl.consultores.invoice.InvoiceViews.Preview;
import cl.consultores.invoice.InvoiceViews.VoidRequest;
import cl.consultores.shared.security.CurrentUser;
import jakarta.validation.Valid;

final class InvoiceControllers {

    private InvoiceControllers() {
    }

    /** Managers (their own projects) and admins (everything). */
    @RestController
    @RequestMapping("/api/v1/invoices")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    static class Invoices {

        private final InvoiceService service;

        Invoices(InvoiceService service) {
            this.service = service;
        }

        @GetMapping
        PageResponse<InvoiceSummary> list(@RequestParam(required = false) Long clientId,
                @RequestParam(required = false) InvoiceStatus status,
                @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
                @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
                @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
            return service.list(CurrentUser.id(), clientId, status, from, to, page, size);
        }

        @GetMapping("/{id}")
        InvoiceDetail detail(@PathVariable long id) {
            return service.detail(CurrentUser.id(), id);
        }

        /** Clients the user may invoice, for the wizard's first step. */
        @GetMapping("/clients")
        List<ClientOption> clients() {
            return service.clients(CurrentUser.id());
        }

        @GetMapping("/billable")
        List<BillableGroup> billable(@RequestParam long clientId,
                @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
                @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
            return service.billable(CurrentUser.id(), clientId, from, to);
        }

        /** Earlier invoices whose period overlaps: the wizard warns, it does not block. */
        @GetMapping("/overlapping")
        List<OverlappingInvoice> overlapping(@RequestParam long clientId,
                @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
                @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
            return service.overlapping(CurrentUser.id(), clientId, from, to);
        }

        @PostMapping("/preview")
        Preview preview(@Valid @RequestBody DraftRequest request) {
            return service.preview(CurrentUser.id(), request);
        }

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        InvoiceDetail issue(@Valid @RequestBody DraftRequest request) {
            return service.issue(CurrentUser.id(), request);
        }

        @PostMapping("/{id}/pay")
        InvoiceDetail pay(@PathVariable long id, @Valid @RequestBody PayRequest request) {
            return service.pay(CurrentUser.id(), id, request.version(), request.paidOn());
        }

        @PostMapping("/{id}/void")
        InvoiceDetail voidInvoice(@PathVariable long id, @Valid @RequestBody VoidRequest request) {
            return service.voidInvoice(CurrentUser.id(), id, request.version(), request.reason());
        }
    }

    /** A contractor's own facturas and boletas, read only. */
    @RestController
    @RequestMapping("/api/v1/me/documents")
    @PreAuthorize("hasRole('CONTRACTOR')")
    static class MyDocuments {

        private final InvoiceService service;

        MyDocuments(InvoiceService service) {
            this.service = service;
        }

        @GetMapping
        List<ContractorDocument> list() {
            return service.documentsOf(CurrentUser.id());
        }
    }
}
