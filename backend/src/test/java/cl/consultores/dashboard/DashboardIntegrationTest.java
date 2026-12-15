package cl.consultores.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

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
import com.jayway.jsonpath.JsonPath;

/**
 * Each role gets only its own block. Other test classes share the database and may approve or bill
 * the demo weeks, so counts are compared with each other rather than with fixed numbers.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class DashboardIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void contractorSeesTheirWeekOnly() throws Exception {
        String monday = LocalDate.now(ZoneId.of("America/Santiago"))
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();
        mvc.perform(get("/api/v1/dashboard").header("Authorization", bearer("contractor@demo.cl")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractor.weekStart").value(monday))
                .andExpect(jsonPath("$.contractor.hoursThisWeek").isNumber())
                .andExpect(jsonPath("$.contractor.weeksAwaitingApproval").isNumber())
                .andExpect(jsonPath("$.invoicing").doesNotExist());
    }

    @Test
    void managerSeesOwnProjectsAndAdminSeesAll() throws Exception {
        String manager = body("manager@demo.cl");
        assertThat(JsonPath.<Object>read(manager, "$.contractor")).isNull();
        assertThat(JsonPath.<Integer>read(manager, "$.invoicing.weeksToApprove")).isNotNegative();
        double managerHours = JsonPath.<Number>read(manager, "$.invoicing.unbilledHours").doubleValue();
        assertThat(managerHours).isPositive(); // the demo's approved weeks
        // The demo has UF-priced contractors, so the estimate needs a UF date.
        assertThat(JsonPath.<String>read(manager, "$.invoicing.ufDate")).isNotNull();
        assertThat(JsonPath.<Number>read(manager, "$.invoicing.unbilledClp").longValue()).isPositive();

        String admin = body("admin@demo.cl");
        assertThat(JsonPath.<Object>read(admin, "$.invoicing.weeksToApprove")).isNull();
        assertThat(JsonPath.<Number>read(admin, "$.invoicing.unbilledHours").doubleValue())
                .isGreaterThanOrEqualTo(managerHours);
    }

    @Test
    void requiresSignIn() throws Exception {
        mvc.perform(get("/api/v1/dashboard")).andExpect(status().isUnauthorized());
    }

    private String body(String email) throws Exception {
        return mvc.perform(get("/api/v1/dashboard").header("Authorization", bearer(email)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private String bearer(String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"demo1234\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }
}
