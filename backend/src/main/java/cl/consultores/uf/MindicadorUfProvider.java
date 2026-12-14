package cl.consultores.uf;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * {@code GET {base}/uf/dd-MM-yyyy} answers {@code {"codigo":"uf","serie":[{"fecha":"…","valor":39643.96}]}};
 * the series is empty when the day has no value yet.
 */
class MindicadorUfProvider implements UfRateProvider {

    private static final Logger log = LoggerFactory.getLogger(MindicadorUfProvider.class);
    private static final DateTimeFormatter PATH_DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final RestClient client;

    MindicadorUfProvider(RestClient client) {
        this.client = client;
    }

    @Override
    public UfSource source() {
        return UfSource.MINDICADOR;
    }

    @Override
    public Optional<BigDecimal> fetch(LocalDate date) {
        try {
            Response response = client.get()
                    .uri("/uf/{date}", PATH_DATE.format(date))
                    .retrieve()
                    .body(Response.class);
            if (response == null || response.serie() == null || response.serie().isEmpty()) {
                return Optional.empty();
            }
            return Optional.ofNullable(response.serie().getFirst().valor());
        } catch (RestClientException e) {
            log.info("mindicador.cl has no UF value for {}: {}", date, e.getMessage());
            return Optional.empty();
        }
    }

    record Response(String codigo, List<Point> serie) {
    }

    record Point(String fecha, BigDecimal valor) {
    }
}
