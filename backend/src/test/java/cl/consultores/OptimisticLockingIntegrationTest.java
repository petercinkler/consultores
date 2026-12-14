package cl.consultores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;

import cl.consultores.shared.chile.Rut;
import com.jayway.jsonpath.JsonPath;

/**
 * Edits from a stale copy are refused, and so are edits that do not say which copy they come from.
 * Skipped when Docker is unavailable; always runs in CI.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class OptimisticLockingIntegrationTest {

    @Autowired
    MockMvc mvc;

    /**
     * Name and access live on app_user, which has no version. Changing only those must still move
     * the contractor's version, or a second admin's stale save would silently undo the first.
     */
    @Test
    void editingOnlyTheLoginOfAContractorStillDetectsAStaleCopy() throws Exception {
        String admin = token("admin@demo.cl", "demo1234");
        String rut = freshRut();
        String created = send(admin, post("/api/v1/admin/contractors"), """
                {"email":"lock.%s@demo.cl","displayName":"Ana Pérez","initialPassword":"secret-pass","rut":"%s",
                 "documentType":"FACTURA","rateCurrency":"CLP","hourlyRate":30000}
                """.formatted(rut, rut))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(created, "$.id");
        int loaded = JsonPath.read(created, "$.version");
        String path = "/api/v1/admin/contractors/" + id;

        // First admin renames her.
        send(admin, put(path), contractorUpdate("Ana Pérez Soto", true, rut, loaded))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(loaded + 1));

        // Second admin, still holding the copy loaded before the rename, disables her.
        send(admin, put(path), contractorUpdate("Ana Pérez", false, rut, loaded))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("conflict.stale"));

        String list = fetch(admin, "/api/v1/admin/contractors");
        List<String> names = JsonPath.read(list, "$[?(@.id == " + id + ")].displayName");
        List<Boolean> enabled = JsonPath.read(list, "$[?(@.id == " + id + ")].enabled");
        assertThat(names).containsExactly("Ana Pérez Soto");
        assertThat(enabled).containsExactly(true);
    }

    @Test
    void adminUpdatesWithoutAVersionAreRefused() throws Exception {
        String admin = token("admin@demo.cl", "demo1234");

        String clients = fetch(admin, "/api/v1/admin/clients");
        int clientId = JsonPath.read(clients, "$[0].id");
        send(admin, put("/api/v1/admin/clients/" + clientId), """
                {"rut":"%s","razonSocial":"%s","active":true}
                """.formatted(JsonPath.<String>read(clients, "$[0].rut"), JsonPath.<String>read(clients, "$[0].razonSocial")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("version.required"));

        String project = fetch(admin, "/api/v1/admin/projects");
        int projectId = JsonPath.read(project, "$[0].id");
        int clientOfProject = JsonPath.read(project, "$[0].clientId");
        int managerId = JsonPath.read(project, "$[0].managerId");
        String name = JsonPath.read(project, "$[0].name");
        List<Integer> contractorIds = JsonPath.read(project, "$[0].contractors[*].id");
        send(admin, put("/api/v1/admin/projects/" + projectId), """
                {"clientId":%d,"name":"%s","managerId":%d,"active":true,"contractorIds":%s}
                """.formatted(clientOfProject, name, managerId, contractorIds))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("version.required"));
    }

    @Test
    void contractorUpdatesWithoutAVersionAreRefused() throws Exception {
        String maria = token("contractor@demo.cl", "demo1234");

        String profile = fetch(maria, "/api/v1/me/contractor");
        send(maria, put("/api/v1/me/contractor"), """
                {"rut":"%s","documentType":"%s"}
                """.formatted(JsonPath.<String>read(profile, "$.rut"), JsonPath.<String>read(profile, "$.documentType")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("version.required"));

        // A week's first save creates it, so it has no version to send. Every later save does.
        String week = "/api/v1/timesheets/2025-07-07";
        int project = JsonPath.<List<Integer>>read(fetch(maria, week), "$.projects[*].id").getFirst();
        String cells = "[{\"projectId\":" + project + ",\"date\":\"2025-07-07\",\"hours\":8}]";
        send(maria, put(week), "{\"cells\":" + cells + "}")
                .andExpect(status().isOk());
        send(maria, put(week), "{\"cells\":" + cells + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("version.required"));
        mvc.perform(post(week + "/submit").header("Authorization", bearer(maria)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("version.required"));
        mvc.perform(get(week).header("Authorization", bearer(maria)))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    private static String contractorUpdate(String displayName, boolean enabled, String rut, int version) {
        return """
                {"displayName":"%s","enabled":%s,"rut":"%s","documentType":"FACTURA","rateCurrency":"CLP",
                 "hourlyRate":30000,"version":%d}
                """.formatted(displayName, enabled, rut, version);
    }

    /** A valid RUT no other test uses, so the test can run against a shared database. */
    private static String freshRut() {
        int body = ThreadLocalRandom.current().nextInt(30_000_000, 40_000_000);
        return body + "-" + Rut.checkDigitOf(body);
    }

    private ResultActions send(String token, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String fetch(String token, String path) throws Exception {
        return mvc.perform(get(path).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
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
