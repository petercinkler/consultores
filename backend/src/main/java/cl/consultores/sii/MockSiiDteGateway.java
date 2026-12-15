package cl.consultores.sii;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import cl.consultores.shared.chile.Rut;

/**
 * Simulated SII. It answers after {@code app.sii.mock.delay}: rejected when the receiver's RUT is
 * listed in {@code app.sii.mock.reject-ruts}, accepted otherwise. The folio is the invoice number,
 * and the track id is random. Documents it handles are shown with a SIMULADO badge.
 */
@Component
class MockSiiDteGateway implements SiiDteGateway {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final SiiProperties properties;
    private final Set<Rut> rejected;
    private final Clock clock;

    MockSiiDteGateway(SiiProperties properties, Clock clock) {
        this.properties = properties;
        this.rejected = properties.rejectRuts().stream().map(Rut::parse).collect(Collectors.toUnmodifiableSet());
        this.clock = clock;
    }

    @Override
    public SiiSubmission send(SiiDocument document) {
        String trackId = "SIM-" + (1_000_000_000L + RANDOM.nextLong(9_000_000_000L));
        return new SiiSubmission(trackId, document.number(), clock.instant());
    }

    @Override
    public Optional<SiiAnswer> status(SiiTracking tracking, Instant now) {
        Instant due = tracking.sentAt().plus(properties.delay());
        if (now.isBefore(due)) {
            return Optional.empty();
        }
        if (rejected.contains(tracking.receiverRut())) {
            return Optional.of(new SiiAnswer(false, "Receptor no autorizado (rechazo simulado)", now));
        }
        return Optional.of(new SiiAnswer(true, "DTE recibido (aceptación simulada)", now));
    }
}
