package cl.consultores.timesheet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import cl.consultores.TestcontainersConfiguration;
import cl.consultores.user.AppUser;
import cl.consultores.user.AppUserRepository;
import cl.consultores.user.Role;
import com.jayway.jsonpath.JsonPath;

/**
 * Contractor saves and submits a week, the manager rejects it, the contractor fixes and resubmits,
 * the manager approves. Also the two-tab conflict and the ownership rules. Uses a week far from the
 * demo seed's. Skipped when Docker is unavailable; always runs in CI.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class TimesheetFlowIntegrationTest {

    private static final String WEEK = "2025-06-02";

    @Autowired
    MockMvc mvc;

    @Autowired
    AppUserRepository users;

    @Test
    void submitRejectFixResubmitApprove() throws Exception {
        String maria = token("contractor@demo.cl", "demo1234");
        String manager = token("manager@demo.cl", "demo1234");
        String path = "/api/v1/timesheets/" + WEEK;

        String week = mvc.perform(get(path).header("Authorization", bearer(maria)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        List<Integer> projects = JsonPath.read(week, "$.projects[*].id");
        int core = projects.get(0);

        String saved = save(maria, path, null, cell(core, "2025-06-02", "8"), cell(core, "2025-06-03", "8"));
        int version = JsonPath.read(saved, "$.version");

        // A second tab still holding the old version loses.
        mvc.perform(put(path).header("Authorization", bearer(maria)).contentType(MediaType.APPLICATION_JSON)
                .content(body(version, cell(core, "2025-06-02", "6"))))
                .andExpect(status().isOk());
        mvc.perform(put(path).header("Authorization", bearer(maria)).contentType(MediaType.APPLICATION_JSON)
                .content(body(version, cell(core, "2025-06-02", "4"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("conflict.stale"));

        version = JsonPath.read(fetch(maria, path), "$.version");
        mvc.perform(post(path + "/submit").header("Authorization", bearer(maria))
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        int review = reviewFor(manager, WEEK);

        // A manager of other projects does not even see it.
        String stranger = otherManagerToken();
        mvc.perform(get("/api/v1/approvals/" + review).header("Authorization", bearer(stranger)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/approvals/" + review + "/approve").header("Authorization", bearer(stranger)))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/approvals/" + review + "/reject").header("Authorization", bearer(manager))
                .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"Martes: 4 h, no 8\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timesheetStatus").value("REJECTED"));

        version = JsonPath.read(fetch(maria, path), "$.version");
        save(maria, path, version, cell(core, "2025-06-02", "6"), cell(core, "2025-06-03", "4"));
        version = JsonPath.read(fetch(maria, path), "$.version");
        mvc.perform(post(path + "/submit").header("Authorization", bearer(maria))
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version + "}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/approvals/" + review + "/approve").header("Authorization", bearer(manager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timesheetStatus").value("APPROVED"))
                .andExpect(jsonPath("$.approval.hours").value(10.0));
    }

    @Test
    void contractorsOnlyReachTheirOwnWeeks() throws Exception {
        String felipe = token("contractor.boleta@demo.cl", "demo1234");
        // María's core-banking project is not Felipe's.
        String week = fetch(felipe, "/api/v1/timesheets/2025-06-09");
        List<String> names = JsonPath.read(week, "$.projects[*].name");
        org.assertj.core.api.Assertions.assertThat(names).doesNotContain("Migración core bancario");
    }

    private String save(String token, String path, Integer version, String... cells) throws Exception {
        return mvc.perform(put(path).header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content(body(version, cells)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String fetch(String token, String path) throws Exception {
        return mvc.perform(get(path)
                .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private int reviewFor(String managerToken, String weekStart) throws Exception {
        List<Integer> ids = JsonPath.read(fetch(managerToken, "/api/v1/approvals"),
                "$[?(@.weekStart == '" + weekStart + "')].id");
        return ids.getFirst();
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

    private static String cell(int project, String date, String hours) {
        return "{\"projectId\":" + project + ",\"date\":\"" + date + "\",\"hours\":" + hours + "}";
    }

    private static String body(Integer version, String... cells) {
        return "{\"version\":" + version + ",\"cells\":[" + String.join(",", cells) + "]}";
    }
}
