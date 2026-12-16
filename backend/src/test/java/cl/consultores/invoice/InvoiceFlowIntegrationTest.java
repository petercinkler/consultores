package cl.consultores.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultMatcher;
import org.testcontainers.junit.jupiter.Testcontainers;

import cl.consultores.TestcontainersConfiguration;
import cl.consultores.shared.chile.ChileTime;
import cl.consultores.user.AppUser;
import cl.consultores.user.AppUserRepository;
import cl.consultores.user.Role;
import com.jayway.jsonpath.JsonPath;

/**
 * Issue, SII answer, pay and void against the demo seed: the approved week three weeks back, for
 * Fintech Demo (María in CLP, Felipe in UF) and for the client the simulated SII always rejects.
 * Skipped when Docker is unavailable; always runs in CI.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class InvoiceFlowIntegrationTest {

    private static final String FINTECH = "77123456-9";
    private static final String REJECTED_BY_SII = "11111111-1";

    @Autowired
    MockMvc mvc;

    @Autowired
    AppUserRepository users;

    @Autowired
    SiiStatusPoller poller;

    // Chile's date, as the API uses: the server's own date (UTC on CI) is a day ahead in the evening.
    private final String from = LocalDate.now(ChileTime.ZONE).minusDays(60).toString();
    private final String to = LocalDate.now(ChileTime.ZONE).toString();

    @Test
    void issueAcceptPay() throws Exception {
        String manager = token("manager@demo.cl", "demo1234");
        int client = clientId(manager, FINTECH);
        String billable = billable(manager, client);
        List<Integer> contractors = JsonPath.read(billable, "$[*].contractorId");
        List<Double> hours = JsonPath.read(billable, "$[*].hours");
        assertThat(hours).containsExactlyInAnyOrder(10.0, 20.0); // María 2 h × 5, Felipe 4 h × 5
        int project = JsonPath.read(billable, "$[0].projectId");

        // Every line in CLP, whatever each contractor's own currency.
        String draft = draft(client, "FACTURA", "CLP", null,
                line(project, contractors.get(0), hours.get(0), 35000),
                line(project, contractors.get(1), hours.get(1), 30000));
        String preview = send(manager, post("/api/v1/invoices/preview"), draft, status().isOk());
        long subtotal = ((Number) JsonPath.read(preview, "$.subtotalClp")).longValue();
        long iva = ((Number) JsonPath.read(preview, "$.iva")).longValue();
        assertThat(iva).isEqualTo(Math.round(subtotal * 0.19));

        String issued = send(manager, post("/api/v1/invoices"), draft, status().isCreated());
        int id = JsonPath.read(issued, "$.id");
        assertThat((String) JsonPath.read(issued, "$.sii.status")).isEqualTo("ENVIADO");
        assertThat((Boolean) JsonPath.read(issued, "$.sii.simulated")).isTrue();
        assertThat((Number) JsonPath.read(issued, "$.total")).isEqualTo(JsonPath.read(preview, "$.total"));

        // The hours are taken now.
        assertThat(JsonPath.<List<?>>read(billable(manager, client), "$")).isEmpty();
        send(manager, post("/api/v1/invoices"), draft, status().isUnprocessableContent());

        // A manager of other projects neither sees the invoice nor the client.
        String stranger = otherManagerToken();
        mvc.perform(get("/api/v1/invoices/" + id).header("Authorization", bearer(stranger)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/invoices/" + id + "/pdf").header("Authorization", bearer(stranger)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/invoices/billable").param("clientId", "" + client).param("from", from)
                .param("to", to).header("Authorization", bearer(stranger)))
                .andExpect(status().isNotFound());

        poller.pollAt(Instant.now().plus(1, ChronoUnit.HOURS));
        String detail = fetch(manager, "/api/v1/invoices/" + id);
        assertThat((String) JsonPath.read(detail, "$.sii.status")).isEqualTo("ACEPTADO");
        int version = JsonPath.read(detail, "$.version");

        send(manager, post("/api/v1/invoices/" + id + "/pay"),
                "{\"version\":" + (version - 1) + ",\"paidOn\":\"" + to + "\"}", status().isConflict());
        send(manager, post("/api/v1/invoices/" + id + "/pay"),
                "{\"version\":" + version + ",\"paidOn\":\"" + to + "\"}", status().isOk());

        // The PDF, in either language, and never for a contractor.
        byte[] pdf = mvc.perform(get("/api/v1/invoices/" + id + "/pdf").header("Authorization", bearer(manager)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", containsString("factura-")))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        mvc.perform(get("/api/v1/invoices/" + id + "/pdf").param("lang", "en")
                .header("Authorization", bearer(manager)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("invoice-")));
        mvc.perform(get("/api/v1/invoices/" + id + "/pdf")
                .header("Authorization", bearer(token("contractor@demo.cl", "demo1234"))))
                .andExpect(status().isForbidden());

        String list = fetch(manager, "/api/v1/invoices?clientId=" + client + "&status=PAID");
        assertThat(JsonPath.<List<Integer>>read(list, "$.items[*].id")).contains(id);

        // María sees the document, with only her own hours.
        String maria = token("contractor@demo.cl", "demo1234");
        String documents = fetch(maria, "/api/v1/me/documents");
        List<Map<String, Object>> mine = JsonPath.read(documents, "$[?(@.id == " + id + ")]");
        assertThat(mine).singleElement().satisfies(d -> {
            assertThat(d.get("hours")).isEqualTo(10.0);
            assertThat(d.get("amountClp")).isEqualTo(350000);
        });
    }

    @Test
    void rejectedBySiiThenVoidedFreesTheHours() throws Exception {
        String admin = token("admin@demo.cl", "demo1234");
        int client = clientId(admin, REJECTED_BY_SII);
        String billable = billable(admin, client);
        int project = JsonPath.read(billable, "$[0].projectId");
        int contractor = JsonPath.read(billable, "$[0].contractorId");

        // A boleta for 5,5 of the 6 approved hours: 192.500 bruto, retention at the issue date's rate.
        String draft = draft(client, "BOLETA_HONORARIOS", "CLP", null, line(project, contractor, 5.5, 35000));
        String issued = send(admin, post("/api/v1/invoices"), draft, status().isCreated());
        int id = JsonPath.read(issued, "$.id");
        assertThat(((Number) JsonPath.read(issued, "$.subtotalClp")).longValue()).isEqualTo(192_500);
        assertThat(((Number) JsonPath.read(issued, "$.iva")).longValue()).isZero();

        poller.pollAt(Instant.now().plus(1, ChronoUnit.HOURS));
        String detail = fetch(admin, "/api/v1/invoices/" + id);
        assertThat((String) JsonPath.read(detail, "$.sii.status")).isEqualTo("RECHAZADO");
        int version = JsonPath.read(detail, "$.version");

        mvc.perform(post("/api/v1/invoices/" + id + "/pay").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version + ",\"paidOn\":\"" + to + "\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("invoice.not-payable"));
        send(admin, post("/api/v1/invoices/" + id + "/void"),
                "{\"version\":" + version + ",\"reason\":\"Rechazada por SII\"}", status().isOk());

        assertThat(JsonPath.<List<Double>>read(billable(admin, client), "$[*].hours")).containsExactly(6.0);
    }

    @Test
    void draftsBreakingTheRulesAreRefusedWithCodes() throws Exception {
        String admin = token("admin@demo.cl", "demo1234");
        int client = clientId(admin, REJECTED_BY_SII);
        String billable = billable(admin, client);
        org.junit.jupiter.api.Assumptions.assumeTrue(!JsonPath.<List<?>>read(billable, "$").isEmpty());
        int project = JsonPath.read(billable, "$[0].projectId");
        int contractor = JsonPath.read(billable, "$[0].contractorId");

        expectCode(admin, draft(client, "FACTURA", "CLP", null, line(project, contractor, 99, 1)),
                "invoice.hours-exceed");
        expectCode(admin, draft(client, "FACTURA", "CLP", null, line(project, contractor, 1.3, 1)),
                "invoice.hours-invalid");
        expectCode(admin, draft(client, "FACTURA", "UF", null, line(project, contractor, 1, 1)),
                "invoice.uf-date-required");
        expectCode(admin, draft(client, "FACTURA", "CLP", null, line(project, contractor, 1, 1),
                line(project, contractor, 1, 1)), "invoice.line-duplicate");
        expectCode(admin, draft(client, "FACTURA", "CLP", null, line(project, 999_999, 1, 1)),
                "invoice.hours-not-billable");
    }

    @Test
    void newRateEndsTheOpenOneAndDeletingRestoresIt() throws Exception {
        String admin = token("admin@demo.cl", "demo1234");
        String created = send(admin, post("/api/v1/admin/tax-rates"),
                "{\"kind\":\"RETENCION_HONORARIOS\",\"rate\":18,\"validFrom\":\"2031-01-01\"}", status().isCreated());
        int id = JsonPath.read(created, "$.id");
        String rates = fetch(admin, "/api/v1/tax-rates");
        assertThat(JsonPath.<List<String>>read(rates, "$[?(@.rate == 17)].validTo")).containsExactly("2031-01-01");

        mvc.perform(post("/api/v1/admin/tax-rates").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"RETENCION_HONORARIOS\",\"rate\":19,\"validFrom\":\"2030-06-01\",\"validTo\":\"2031-06-01\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("tax.rate-overlap"));

        mvc.perform(delete("/api/v1/admin/tax-rates/" + id).header("Authorization", bearer(admin)))
                .andExpect(status().isNoContent());
        rates = fetch(admin, "/api/v1/tax-rates");
        assertThat(JsonPath.<List<Object>>read(rates, "$[?(@.rate == 17)].validTo")).containsExactly((Object) null);
    }

    private void expectCode(String token, String draft, String code) throws Exception {
        mvc.perform(post("/api/v1/invoices/preview").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(draft))
                .andExpect(jsonPath("$.code").value(code));
    }

    private int clientId(String token, String rut) throws Exception {
        List<Integer> ids = JsonPath.read(fetch(token, "/api/v1/invoices/clients"), "$[?(@.rut == '" + rut + "')].id");
        return ids.getFirst();
    }

    private String billable(String token, int client) throws Exception {
        return fetch(token, "/api/v1/invoices/billable?clientId=" + client + "&from=" + from + "&to=" + to);
    }

    private String draft(int client, String type, String currency, String ufDate, String... lines) {
        return "{\"clientId\":" + client + ",\"periodFrom\":\"" + from + "\",\"periodTo\":\"" + to
                + "\",\"documentType\":\"" + type + "\",\"currency\":\"" + currency + "\",\"ufDate\":"
                + (ufDate == null ? "null" : "\"" + ufDate + "\"") + ",\"lines\":[" + String.join(",", lines) + "]}";
    }

    private static String line(int project, int contractor, double hours, double rate) {
        return "{\"projectId\":" + project + ",\"contractorId\":" + contractor + ",\"description\":\"Servicios\","
                + "\"hours\":" + hours + ",\"rate\":" + rate + "}";
    }

    private String send(String token, MockHttpServletRequestBuilder request, String body, ResultMatcher expected)
            throws Exception {
        return mvc.perform(request.header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(expected)
                .andReturn().getResponse().getContentAsString();
    }

    private String fetch(String token, String path) throws Exception {
        return mvc.perform(get(path).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String otherManagerToken() throws Exception {
        String email = "otro.manager@demo.cl";
        if (users.findByEmailIgnoreCase(email).isEmpty()) {
            users.save(new AppUser(email, "{noop}secret-pass", "Otra Jefa", Role.MANAGER));
        }
        return token(email, "secret-pass");
    }

    private String token(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
