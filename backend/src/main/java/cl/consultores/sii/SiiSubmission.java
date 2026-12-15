package cl.consultores.sii;

import java.time.Instant;

public record SiiSubmission(String trackId, long folio, Instant sentAt) {
}
