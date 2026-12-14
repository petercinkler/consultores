package cl.consultores.contractor;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.consultores.invoice.DocumentType;
import cl.consultores.invoice.InvoiceCurrency;
import cl.consultores.shared.chile.Rut;
import cl.consultores.shared.web.BusinessRuleException;
import cl.consultores.shared.web.ConflictException;
import cl.consultores.shared.web.NotFoundException;
import cl.consultores.shared.web.Versions;
import cl.consultores.user.AppUser;
import cl.consultores.user.AppUserRepository;
import cl.consultores.user.Role;

@Service
@Transactional
public class ContractorService {

    private final ContractorRepository contractors;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    ContractorService(ContractorRepository contractors, AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.contractors = contractors;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<ContractorResponse> list() {
        return contractors.findAllWithUser().stream().map(ContractorResponse::from).toList();
    }

    /** Creates the CONTRACTOR login and its billing profile together. */
    public ContractorResponse create(String email, String displayName, String initialPassword, Rut rut,
            DocumentType documentType, InvoiceCurrency rateCurrency, BigDecimal hourlyRate) {
        if (users.findByEmailIgnoreCase(AppUser.normalizeEmail(email)).isPresent()) {
            throw new ConflictException("user.email-taken", "E-mail already in use: " + email);
        }
        ensureRutFree(rut, null);
        AppUser user = users.save(new AppUser(email, passwordEncoder.encode(initialPassword), displayName.trim(),
                Role.CONTRACTOR));
        Contractor contractor = new Contractor(user, rut, documentType, rateCurrency, hourlyRate);
        return ContractorResponse.from(contractors.saveAndFlush(contractor));
    }

    public ContractorResponse update(long id, Long version, String displayName, boolean enabled, Rut rut,
            DocumentType documentType, InvoiceCurrency rateCurrency, BigDecimal hourlyRate) {
        Contractor contractor = contractors.findById(id)
                .orElseThrow(() -> new NotFoundException("contractor.not-found", "No contractor " + id));
        Versions.check(version, contractor.getVersion());
        ensureRutFree(rut, id);
        contractor.getUser().setDisplayName(displayName.trim());
        contractor.getUser().setEnabled(enabled);
        contractor.updateOwnProfile(rut, documentType);
        contractor.updateTerms(rateCurrency, hourlyRate);
        return ContractorResponse.from(contractors.saveAndFlush(contractor));
    }

    @Transactional(readOnly = true)
    public ContractorResponse profileOf(long userId) {
        return ContractorResponse.from(byUser(userId));
    }

    public ContractorResponse updateOwnProfile(long userId, Long version, Rut rut, DocumentType documentType) {
        Contractor contractor = byUser(userId);
        Versions.check(version, contractor.getVersion());
        ensureRutFree(rut, contractor.getId());
        contractor.updateOwnProfile(rut, documentType);
        return ContractorResponse.from(contractors.saveAndFlush(contractor));
    }

    public Contractor byUser(long userId) {
        return contractors.findByUserId(userId).orElseThrow(() -> new BusinessRuleException("contractor.no-profile",
                "User " + userId + " has no contractor profile yet"));
    }

    private void ensureRutFree(Rut rut, Long ownId) {
        contractors.findByRut(rut).filter(other -> !other.getId().equals(ownId)).ifPresent(other -> {
            throw new ConflictException("contractor.rut-taken", "RUT " + rut + " already belongs to a contractor");
        });
    }
}
