package cl.consultores.sii;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param delay       how long the simulated SII takes to answer
 * @param rejectRuts  receivers the simulated SII always rejects, so the demo can show a rejection
 * @param pollEvery   how often issued documents are checked for an answer
 */
@ConfigurationProperties("app.sii.mock")
public record SiiProperties(Duration delay, List<String> rejectRuts, Duration pollEvery) {

    public SiiProperties {
        delay = delay == null ? Duration.ofSeconds(5) : delay;
        rejectRuts = rejectRuts == null ? List.of() : List.copyOf(rejectRuts);
        pollEvery = pollEvery == null ? Duration.ofSeconds(2) : pollEvery;
    }
}
