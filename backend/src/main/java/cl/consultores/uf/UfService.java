package cl.consultores.uf;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.consultores.shared.chile.ChileTime;

/**
 * The UF value for a day, from the {@code uf_value} cache or the providers.
 *
 * <ol>
 * <li>A cached real value (CMF, mindicador) is final: UF values never change once published.</li>
 * <li>Otherwise ask the providers in order and cache the first answer.</li>
 * <li>If none answers, fall back to a DEMO value when the demo seed has one, else fail.</li>
 * </ol>
 * After all providers fail, they are left alone for {@code app.uf.retry-after-failure}, so an
 * offline demo does not wait for timeouts on every request.
 */
@Service
public class UfService {

    private static final Logger log = LoggerFactory.getLogger(UfService.class);
    /** Banco Central publishes values up to the 9th of the next month; nothing exists beyond that. */
    private static final int MAX_DAYS_AHEAD = 40;

    private final UfValueRepository values;
    private final List<UfRateProvider> providers;
    private final UfProperties properties;
    private final Clock clock;
    private volatile Instant providersDownUntil = Instant.MIN;

    UfService(UfValueRepository values, List<UfRateProvider> providers, UfProperties properties, Clock clock) {
        this.values = values;
        this.providers = providers;
        this.properties = properties;
        this.clock = clock;
    }

    /** Cached values up to today, newest first. Listing never calls a provider. */
    @Transactional(readOnly = true)
    public List<UfValue> recent(int count) {
        return values.findByDateLessThanEqualOrderByDateDesc(ChileTime.today(clock), Limit.of(count));
    }

    @Transactional
    public UfValue valueOn(LocalDate date) {
        Optional<UfValue> cached = values.findById(date);
        if (cached.isPresent() && cached.get().getSource() != UfSource.DEMO) {
            return cached.get();
        }
        Optional<UfValue> fetched = fetch(date);
        if (fetched.isPresent()) {
            return values.save(fetched.get());
        }
        return cached.orElseThrow(() -> new UfUnavailableException(date));
    }

    private Optional<UfValue> fetch(LocalDate date) {
        Instant now = clock.instant();
        if (providers.isEmpty() || now.isBefore(providersDownUntil)
                || date.isAfter(ChileTime.today(clock).plusDays(MAX_DAYS_AHEAD))) {
            return Optional.empty();
        }
        for (UfRateProvider provider : providers) {
            Optional<BigDecimal> value = provider.fetch(date);
            if (value.isPresent()) {
                return Optional.of(new UfValue(date, value.get(), provider.source(), now));
            }
        }
        providersDownUntil = now.plus(properties.retryAfterFailure());
        log.warn("No UF provider answered for {}; using cached values only until {}", date, providersDownUntil);
        return Optional.empty();
    }
}
