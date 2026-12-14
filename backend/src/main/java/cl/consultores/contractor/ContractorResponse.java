package cl.consultores.contractor;

import java.math.BigDecimal;

import cl.consultores.invoice.DocumentType;
import cl.consultores.invoice.InvoiceCurrency;

public record ContractorResponse(Long id, Long userId, String email, String displayName, boolean enabled, String rut,
        DocumentType documentType, InvoiceCurrency rateCurrency, BigDecimal hourlyRate, long version) {

    public static ContractorResponse from(Contractor c) {
        return new ContractorResponse(c.getId(), c.getUser().getId(), c.getUser().getEmail(),
                c.getUser().getDisplayName(), c.getUser().isEnabled(), c.getRut().normalized(), c.getDocumentType(),
                c.getRateCurrency(), c.getHourlyRate(), c.getVersion());
    }
}
