package cl.consultores.sii;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import cl.consultores.invoice.DocumentType;
import cl.consultores.shared.chile.Rut;

class MockSiiDteGatewayTest {

    private static final Instant SENT = Instant.parse("2026-12-15T15:00:00Z");
    private static final Rut ACCEPTED = Rut.parse("76543210-3");
    private static final Rut REJECTED = Rut.parse("11.111.111-1");

    private final MockSiiDteGateway sii = new MockSiiDteGateway(
            new SiiProperties(Duration.ofSeconds(5), List.of("11111111-1"), Duration.ofSeconds(2)),
            Clock.fixed(SENT, ZoneOffset.UTC));

    @Test
    void sendAnswersWithTrackIdAndTheNumberAsFolio() {
        SiiSubmission submission = sii.send(new SiiDocument(1042, DocumentType.FACTURA, ACCEPTED,
                LocalDate.of(2026, 12, 15), 119_000));

        assertThat(submission.trackId()).startsWith("SIM-");
        assertThat(submission.folio()).isEqualTo(1042);
        assertThat(submission.sentAt()).isEqualTo(SENT);
    }

    @Test
    void staysSilentUntilTheDelayPasses() {
        assertThat(sii.status(new SiiTracking("SIM-1", ACCEPTED, SENT), SENT.plusSeconds(4))).isEmpty();
    }

    @Test
    void acceptsAfterTheDelay() {
        var answer = sii.status(new SiiTracking("SIM-1", ACCEPTED, SENT), SENT.plusSeconds(5)).orElseThrow();

        assertThat(answer.accepted()).isTrue();
        assertThat(answer.answeredAt()).isEqualTo(SENT.plusSeconds(5));
    }

    @Test
    void rejectsListedReceivers() {
        var answer = sii.status(new SiiTracking("SIM-1", REJECTED, SENT), SENT.plusSeconds(10)).orElseThrow();

        assertThat(answer.accepted()).isFalse();
        assertThat(answer.message()).contains("simulado");
    }
}
