package cl.consultores.sii;

import java.time.Instant;

import cl.consultores.shared.chile.Rut;

/** Enough to ask about a document sent earlier. */
public record SiiTracking(String trackId, Rut receiverRut, Instant sentAt) {
}
