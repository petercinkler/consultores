package cl.consultores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import cl.consultores.tax.TaxKind;
import cl.consultores.tax.TaxRateService;
import cl.consultores.uf.UfService;
import cl.consultores.uf.UfSource;

/** Tax rates, UF cache and the indicators endpoint against PostgreSQL with the demo seed, offline. */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@TestPropertySource(properties = "app.uf.mindicador.enabled=false")
class ChileanRulesIntegrationTest {

    @Autowired
    TaxRateService taxRates;

    @Autowired
    UfService uf;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    MockMvc mvc;

    @Test
    void retentionFollowsTheYearOfTheIssueDate() {
        assertThat(taxRates.percentOn(TaxKind.RETENCION_HONORARIOS, LocalDate.of(2025, 12, 31))).isEqualByComparingTo("14.50");
        assertThat(taxRates.percentOn(TaxKind.RETENCION_HONORARIOS, LocalDate.of(2026, 1, 1))).isEqualByComparingTo("15.25");
        assertThat(taxRates.percentOn(TaxKind.RETENCION_HONORARIOS, LocalDate.of(2031, 6, 1))).isEqualByComparingTo("17.00");
        assertThat(taxRates.percentOn(TaxKind.IVA, LocalDate.of(2026, 12, 14))).isEqualByComparingTo("19.00");
    }

    @Test
    void databaseRejectsOverlappingRates() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO tax_rate (kind, rate, valid_from, valid_to)
                VALUES ('RETENCION_HONORARIOS', 15.00, DATE '2026-06-01', DATE '2026-07-01')
                """)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void demoUfValuesServeOfflineDemos() {
        var value = uf.valueOn(LocalDate.of(2026, 12, 14));
        assertThat(value.getSource()).isEqualTo(UfSource.DEMO);
        assertThat(value.getValue()).isBetween(new BigDecimal("39000"), new BigDecimal("43000"));
    }

    @Test
    void indicatorsEndpoint() throws Exception {
        mvc.perform(get("/api/v1/indicators").param("date", "2026-03-15")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CONTRACTOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iva").value(19.0))
                .andExpect(jsonPath("$.retencionHonorarios").value(15.25))
                .andExpect(jsonPath("$.uf.source").value("DEMO"));
        mvc.perform(get("/api/v1/uf/2030-01-01").with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("uf.unavailable"));
    }
}
