package cl.consultores.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Testcontainers;

import cl.consultores.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;

/**
 * End to end against PostgreSQL with the demo seed: login, /me, refresh rotation, reuse detection
 * and logout. Skipped when Docker is unavailable; always runs in CI.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class AuthFlowIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void loginRefreshRotationReuseDetectionAndLogout() throws Exception {
        MvcResult login = login("Manager@Demo.cl", "demo1234"); // e-mail matching ignores case
        String access = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
        Cookie first = login.getResponse().getCookie("refresh_token");
        assertThat(first).isNotNull();

        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("MANAGER"));

        // Rotation: the first cookie buys a second one.
        MvcResult refreshed = mvc.perform(post("/api/v1/auth/refresh").cookie(first))
                .andExpect(status().isOk()).andReturn();
        Cookie second = refreshed.getResponse().getCookie("refresh_token");
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        // Reuse of the first cookie: rejected, and the whole session is revoked…
        mvc.perform(post("/api/v1/auth/refresh").cookie(first))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("auth.invalid-refresh-token"));
        // …so the legitimate second cookie is dead too.
        mvc.perform(post("/api/v1/auth/refresh").cookie(second)).andExpect(status().isUnauthorized());

        // A fresh login, then logout revokes it.
        Cookie third = login("manager@demo.cl", "demo1234").getResponse().getCookie("refresh_token");
        mvc.perform(post("/api/v1/auth/logout").cookie(third)).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/refresh").cookie(third)).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordAndUnknownUserLookTheSame() throws Exception {
        for (String email : new String[] { "admin@demo.cl", "nobody@demo.cl" }) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"" + email + "\",\"password\":\"wrong\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("auth.invalid-credentials"));
        }
    }

    @Test
    void adminApiFollowsRoles() throws Exception {
        String admin = token("admin@demo.cl");
        String contractor = token("contractor@demo.cl");
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                // Other integration tests share this database and may add users, so check the seeded ones only.
                .andExpect(jsonPath("$[*].email").value(hasItems(
                        "admin@demo.cl", "manager@demo.cl", "contractor@demo.cl", "contractor.boleta@demo.cl")));
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + contractor))
                .andExpect(status().isForbidden());
    }

    private String token(String email) throws Exception {
        return JsonPath.read(login(email, "demo1234").getResponse().getContentAsString(), "$.accessToken");
    }

    private MvcResult login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
    }
}
