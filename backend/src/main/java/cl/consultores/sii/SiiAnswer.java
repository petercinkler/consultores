package cl.consultores.sii;

import java.time.Instant;

public record SiiAnswer(boolean accepted, String message, Instant answeredAt) {
}
