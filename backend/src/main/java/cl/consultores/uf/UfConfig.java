package cl.consultores.uf;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/** Providers in priority order: CMF (official, needs a key), then mindicador.cl. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(UfProperties.class)
class UfConfig {

    private static final Logger log = LoggerFactory.getLogger(UfConfig.class);

    @Bean
    List<UfRateProvider> ufRateProviders(UfProperties properties, RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(properties.timeout());
        requests.setReadTimeout(properties.timeout());

        List<UfRateProvider> providers = new ArrayList<>();
        if (StringUtils.hasText(properties.cmf().apiKey())) {
            providers.add(new CmfUfProvider(
                    builder.clone().requestFactory(requests).baseUrl(properties.cmf().baseUrl()).build(),
                    properties.cmf().apiKey()));
        }
        if (properties.mindicador().enabled()) {
            providers.add(new MindicadorUfProvider(
                    builder.clone().requestFactory(requests).baseUrl(properties.mindicador().baseUrl()).build()));
        }
        log.info("UF providers: {}", providers.stream().map(UfRateProvider::source).toList());
        return providers;
    }
}
