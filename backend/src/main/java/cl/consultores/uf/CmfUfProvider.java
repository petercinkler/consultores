package cl.consultores.uf;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * {@code GET {base}/uf/{yyyy}/{MM}/dias/{dd}?apikey=…&formato=json} answers
 * {@code {"UFs":[{"Valor":"39.643,96","Fecha":"2025-12-14"}]}}: note the Chilean number format.
 */
class CmfUfProvider implements UfRateProvider {

    private static final Logger log = LoggerFactory.getLogger(CmfUfProvider.class);

    private final RestClient client;
    private final String apiKey;

    CmfUfProvider(RestClient client, String apiKey) {
        this.client = client;
        this.apiKey = apiKey;
    }

    @Override
    public UfSource source() {
        return UfSource.CMF;
    }

    @Override
    public Optional<BigDecimal> fetch(LocalDate date) {
        try {
            Response response = client.get()
                    .uri("/uf/{y}/{m}/dias/{d}?apikey={key}&formato=json",
                            date.getYear(), "%02d".formatted(date.getMonthValue()),
                            "%02d".formatted(date.getDayOfMonth()), apiKey)
                    .retrieve()
                    .body(Response.class);
            if (response == null || response.values() == null) {
                return Optional.empty();
            }
            return response.values().stream()
                    .filter(entry -> date.toString().equals(entry.date()))
                    .findFirst()
                    .map(entry -> parseChileanNumber(entry.value()));
        } catch (RestClientException | IllegalArgumentException e) {
            log.info("CMF has no UF value for {}: {}", date, e.getMessage());
            return Optional.empty();
        }
    }

    /** {@code "39.643,96"} → 39643.96 */
    static BigDecimal parseChileanNumber(String text) {
        return new BigDecimal(text.trim().replace(".", "").replace(',', '.'));
    }

    record Response(@JsonProperty("UFs") List<Entry> values) {
    }

    record Entry(@JsonProperty("Valor") String value, @JsonProperty("Fecha") String date) {
    }
}
