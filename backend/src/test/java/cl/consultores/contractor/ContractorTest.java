package cl.consultores.contractor;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import cl.consultores.invoice.DocumentType;
import cl.consultores.invoice.InvoiceCurrency;
import cl.consultores.shared.chile.Rut;
import cl.consultores.user.AppUser;
import cl.consultores.user.Role;

/** The version bump itself needs Hibernate: see OptimisticLockingIntegrationTest. */
class ContractorTest {

    private final AppUser user = new AppUser("ana@demo.cl", "{noop}x", "Ana Pérez", Role.CONTRACTOR);
    private final Contractor contractor = new Contractor(user, Rut.parse("15876543-8"), DocumentType.FACTURA,
            InvoiceCurrency.CLP, new BigDecimal("30000"));

    @Test
    void updateLoginWritesNameAndAccessToTheLogin() {
        contractor.updateLogin("Ana Pérez Soto", false);

        assertThat(user.getDisplayName()).isEqualTo("Ana Pérez Soto");
        assertThat(user.isEnabled()).isFalse();
    }

    @Test
    void updateLoginWithTheSameValuesChangesNothing() {
        contractor.updateLogin("Ana Pérez", true);

        assertThat(user.getDisplayName()).isEqualTo("Ana Pérez");
        assertThat(user.isEnabled()).isTrue();
    }
}
