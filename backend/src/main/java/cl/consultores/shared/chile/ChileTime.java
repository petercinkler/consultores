package cl.consultores.shared.chile;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Business dates (UF of the day, tax rate in force) follow the Chilean calendar, not UTC. */
public final class ChileTime {

    public static final ZoneId ZONE = ZoneId.of("America/Santiago");

    private ChileTime() {
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZONE));
    }
}
