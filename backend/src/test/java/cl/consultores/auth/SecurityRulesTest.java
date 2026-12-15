package cl.consultores.auth;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import cl.consultores.auth.AccessTokenService.AccessToken;
import cl.consultores.auth.RefreshTokenService.IssuedRefreshToken;
import cl.consultores.support.ImportApiSecurity;
import cl.consultores.user.AppUser;
import cl.consultores.user.AppUserRepository;
import cl.consultores.user.Role;

/**
 * The real filter chain, JWT decoder and error handler, without a database. Covers who may call
 * what, and that every failure is a problem+json body the front end can translate.
 */
@WebMvcTest
@ImportApiSecurity
@Import(AccessTokenService.class)
class SecurityRulesTest {

    private static final String ADMIN_USERS = "/api/v1/admin/users";

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessTokenService accessTokens;

    @MockitoBean
    AuthService authService;

    @MockitoBean
    AppUserRepository users;

    // Other controllers in the slice; not exercised here.
    @MockitoBean
    cl.consultores.tax.TaxRateService taxRates;

    @MockitoBean
    cl.consultores.uf.UfService uf;

    @MockitoBean
    cl.consultores.dashboard.DashboardService dashboard;

    @MockitoBean
    cl.consultores.invoice.InvoicePdf invoicePdf;

    @MockitoBean
    cl.consultores.client.ClientRepository clients;

    @MockitoBean
    cl.consultores.contractor.ContractorService contractorService;

    @MockitoBean
    cl.consultores.contractor.ContractorRepository contractorRepository;

    @MockitoBean
    cl.consultores.project.ProjectRepository projects;

    @MockitoBean
    cl.consultores.timesheet.TimesheetService timesheets;

    @MockitoBean
    cl.consultores.timesheet.ApprovalService approvals;

    @MockitoBean
    cl.consultores.invoice.InvoiceService invoices;

    @Test
    void eachAreaIsLimitedToItsRole() throws Exception {
        record Rule(String path, Set<Role> allowed) {
        }
        List<Rule> rules = List.of(
                new Rule("/api/v1/timesheets", Set.of(Role.CONTRACTOR)),
                new Rule("/api/v1/me/contractor", Set.of(Role.CONTRACTOR)),
                new Rule("/api/v1/me/documents", Set.of(Role.CONTRACTOR)),
                new Rule("/api/v1/approvals", Set.of(Role.MANAGER)),
                new Rule("/api/v1/invoices", Set.of(Role.MANAGER, Role.ADMIN)),
                new Rule("/api/v1/invoices/clients", Set.of(Role.MANAGER, Role.ADMIN)),
                new Rule("/api/v1/admin/clients", Set.of(Role.ADMIN)),
                new Rule("/api/v1/admin/contractors", Set.of(Role.ADMIN)),
                new Rule("/api/v1/admin/projects", Set.of(Role.ADMIN)));
        for (Rule rule : rules) {
            for (Role role : Role.values()) {
                var request = get(rule.path()).with(jwt().jwt(j -> j.subject("1"))
                        .authorities(new SimpleGrantedAuthority(role.authority())));
                var expected = rule.allowed().contains(role) ? status().isOk() : status().isForbidden();
                mvc.perform(request).andExpect(expected);
            }
        }
    }

    @Test
    void anonymousRequestGets401ProblemWithBearerChallenge() throws Exception {
        mvc.perform(get(ADMIN_USERS))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("auth.unauthorized"));
    }

    @Test
    void contractorAndManagerAreForbiddenFromAdminApi() throws Exception {
        for (Role role : List.of(Role.CONTRACTOR, Role.MANAGER)) {
            mvc.perform(get(ADMIN_USERS).with(jwt().authorities(new SimpleGrantedAuthority(role.authority()))))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("auth.forbidden"));
        }
    }

    @Test
    void adminMayListUsers() throws Exception {
        given(users.findAll(any(org.springframework.data.domain.Sort.class)))
                .willReturn(List.of(user(1L, "admin@demo.cl", Role.ADMIN)));
        mvc.perform(get(ADMIN_USERS).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("admin@demo.cl"))
                .andExpect(jsonPath("$[0].roles[0]").value("ADMIN"));
    }

    @Test
    void realSignedTokenCarriesRolesClaim() throws Exception {
        AppUser admin = user(1L, "admin@demo.cl", Role.ADMIN);
        AppUser contractor = user(2L, "contractor@demo.cl", Role.CONTRACTOR);
        given(users.findAll(any(org.springframework.data.domain.Sort.class))).willReturn(List.of(admin));

        mvc.perform(get(ADMIN_USERS).header("Authorization", "Bearer " + accessTokens.issue(admin).value()))
                .andExpect(status().isOk());
        mvc.perform(get(ADMIN_USERS).header("Authorization", "Bearer " + accessTokens.issue(contractor).value()))
                .andExpect(status().isForbidden());
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        String token = accessTokens.issue(user(1L, "admin@demo.cl", Role.ADMIN)).value();
        String tampered = token.substring(0, token.length() - 4) + "AAAA";
        mvc.perform(get(ADMIN_USERS).header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meReturnsTheUserBehindTheToken() throws Exception {
        AppUser contractor = user(7L, "contractor@demo.cl", Role.CONTRACTOR);
        given(users.findById(7L)).willReturn(Optional.of(contractor));
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessTokens.issue(contractor).value()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("contractor@demo.cl"))
                .andExpect(jsonPath("$.roles[0]").value("CONTRACTOR"));
    }

    @Test
    void publicEndpointsNeedNoToken() throws Exception {
        mvc.perform(get("/api/v1/meta")).andExpect(status().isOk());
    }

    @Test
    void loginValidatesInputWithTranslatableCodes() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"not-an-email\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.errors[?(@.field=='email')].code").value("Email"))
                .andExpect(jsonPath("$.errors[?(@.field=='password')].code").value("NotBlank"));
    }

    @Test
    void wrongPasswordGivesGenericInvalidCredentials() throws Exception {
        given(authService.login(eq("admin@demo.cl"), eq("nope"))).willThrow(new BadCredentialsException("bad"));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@demo.cl\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("auth.invalid-credentials"));
    }

    @Test
    void loginSetsHardenedRefreshCookieAndKeepsItOutOfTheBody() throws Exception {
        AppUser admin = user(1L, "admin@demo.cl", Role.ADMIN);
        Instant soon = Instant.now().plus(1, ChronoUnit.DAYS);
        given(authService.login("admin@demo.cl", "demo1234")).willReturn(new AuthService.Session(admin,
                new AccessToken("access.jwt.value", Instant.now().plusSeconds(900)),
                new IssuedRefreshToken("raw-refresh-token", soon)));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@demo.cl\",\"password\":\"demo1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access.jwt.value"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.displayName").value("Test admin@demo.cl"))
                .andExpect(content().string(not(containsString("raw-refresh-token"))))
                .andExpect(header().string("Set-Cookie", allOf(
                        startsWith("refresh_token=raw-refresh-token"),
                        containsString("Path=/api/v1/auth"),
                        containsString("HttpOnly"),
                        containsString("Secure"),
                        containsString("SameSite=Strict"))));
    }

    @Test
    void failedRefreshAnswers401AndClearsTheCookie() throws Exception {
        given(authService.refresh(any())).willThrow(new InvalidRefreshTokenException("reused"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(new jakarta.servlet.http.Cookie("refresh_token", "x")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("auth.invalid-refresh-token"))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
    }

    private static AppUser user(Long id, String email, Role role) {
        AppUser user = new AppUser(email, "{noop}x", "Test " + email, role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
