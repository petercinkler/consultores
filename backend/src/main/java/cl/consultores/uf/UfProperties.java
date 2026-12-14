package cl.consultores.uf;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param timeout           per HTTP call to a provider
 * @param retryAfterFailure after every provider failed, use cached/demo values only for this long
 */
@ConfigurationProperties("app.uf")
public record UfProperties(
        @DefaultValue Cmf cmf,
        @DefaultValue Mindicador mindicador,
        @DefaultValue("3s") Duration timeout,
        @DefaultValue("10m") Duration retryAfterFailure) {

    /** CMF (Comisión para el Mercado Financiero) API; enabled when an API key is set. */
    public record Cmf(String apiKey,
            @DefaultValue("https://api.cmfchile.cl/api-sbifv3/recursos_api") String baseUrl) {
    }

    /** mindicador.cl: free, no key, unofficial mirror of Banco Central figures. */
    public record Mindicador(@DefaultValue("true") boolean enabled,
            @DefaultValue("https://mindicador.cl/api") String baseUrl) {
    }
}
