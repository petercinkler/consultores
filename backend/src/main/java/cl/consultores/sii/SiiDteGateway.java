package cl.consultores.sii;

import java.time.Instant;
import java.util.Optional;

/**
 * Port to SII's electronic document (DTE) service. The only adapter is {@link MockSiiDteGateway}:
 * no real DTE is ever sent. A real integration would add an adapter and change nothing else.
 */
public interface SiiDteGateway {

    /** Sends a document; SII answers right away with a track id and later with a verdict. */
    SiiSubmission send(SiiDocument document);

    /** The verdict on a sent document, or empty while SII is still processing it. */
    Optional<SiiAnswer> status(SiiTracking tracking, Instant now);
}
