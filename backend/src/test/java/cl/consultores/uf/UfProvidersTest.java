package cl.consultores.uf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Response shapes as documented by CMF and mindicador.cl, replayed with MockRestServiceServer. */
class UfProvidersTest {

    private static final LocalDate DAY = LocalDate.of(2025, 12, 14);

    @Test
    void cmfParsesChileanNumberFormat() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://cmf.test/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://cmf.test/api/uf/2025/12/dias/14?apikey=secret&formato=json"))
                .andRespond(withSuccess("""
                        {"UFs":[{"Valor":"39.643,96","Fecha":"2025-12-14"}]}
                        """, MediaType.APPLICATION_JSON));

        var provider = new CmfUfProvider(builder.build(), "secret");

        assertThat(provider.fetch(DAY)).hasValueSatisfying(v -> assertThat(v).isEqualByComparingTo("39643.96"));
        server.verify();
    }

    @Test
    void cmfErrorsBecomeEmpty() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://cmf.test/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://cmf.test/api/uf/2025/12/dias/14?apikey=bad&formato=json"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"CodigoHTTP\":422,\"CodigoError\":92,\"Mensaje\":\"API key no ha sido suministrada\"}"));

        assertThat(new CmfUfProvider(builder.build(), "bad").fetch(DAY)).isEmpty();
    }

    @Test
    void mindicadorReadsTheSeries() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://mindicador.test/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://mindicador.test/api/uf/14-12-2025"))
                .andRespond(withSuccess("""
                        {"version":"1.7.0","autor":"mindicador.cl","codigo":"uf","nombre":"Unidad de fomento (UF)",
                         "unidad_medida":"Pesos","serie":[{"fecha":"2025-12-14T03:00:00.000Z","valor":39643.96}]}
                        """, MediaType.APPLICATION_JSON));

        var provider = new MindicadorUfProvider(builder.build());

        assertThat(provider.fetch(DAY)).hasValueSatisfying(v -> assertThat(v).isEqualByComparingTo("39643.96"));
    }

    @Test
    void mindicadorEmptySeriesOrFailureBecomesEmpty() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://mindicador.test/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://mindicador.test/api/uf/14-12-2025"))
                .andRespond(withSuccess("{\"codigo\":\"uf\",\"serie\":[]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://mindicador.test/api/uf/14-12-2025")).andRespond(withServerError());
        server.expect(requestTo("https://mindicador.test/api/uf/14-12-2025")).andRespond(withResourceNotFound());

        var provider = new MindicadorUfProvider(builder.build());

        assertThat(provider.fetch(DAY)).isEmpty();
        assertThat(provider.fetch(DAY)).isEmpty();
        assertThat(provider.fetch(DAY)).isEmpty();
    }

    @Test
    void chileanNumbers() {
        assertThat(CmfUfProvider.parseChileanNumber("39.643,96")).isEqualByComparingTo("39643.96");
        assertThat(CmfUfProvider.parseChileanNumber(" 1.000 ")).isEqualByComparingTo("1000");
    }
}
