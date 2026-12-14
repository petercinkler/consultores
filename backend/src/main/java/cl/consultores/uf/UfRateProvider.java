package cl.consultores.uf;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/** A source of official daily UF values. Implementations return empty instead of throwing. */
public interface UfRateProvider {

    UfSource source();

    Optional<BigDecimal> fetch(LocalDate date);
}
