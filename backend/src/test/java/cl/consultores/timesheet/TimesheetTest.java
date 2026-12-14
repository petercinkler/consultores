package cl.consultores.timesheet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import cl.consultores.client.Client;
import cl.consultores.contractor.Contractor;
import cl.consultores.invoice.DocumentType;
import cl.consultores.invoice.InvoiceCurrency;
import cl.consultores.project.Project;
import cl.consultores.shared.chile.Rut;
import cl.consultores.timesheet.Timesheet.Cell;
import cl.consultores.user.AppUser;
import cl.consultores.user.Role;

/** The timesheet rules, without Spring or a database. */
class TimesheetTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);
    private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");

    AppUser managerA = withId(new AppUser("a@demo.cl", "x", "Ana", Role.MANAGER), 10L);
    AppUser managerB = withId(new AppUser("b@demo.cl", "x", "Beto", Role.MANAGER), 11L);
    Project core;
    Project api;
    Set<Long> assigned;
    Timesheet sheet;

    @BeforeEach
    void setUp() {
        Client client = new Client(Rut.parse("76543210-3"), "Banco Demo S.A.");
        core = withId(new Project(client, "Core", managerA), 1L);
        api = withId(new Project(client, "API", managerB), 2L);
        assigned = Set.of(1L, 2L);
        AppUser user = new AppUser("c@demo.cl", "x", "María", Role.CONTRACTOR);
        Contractor contractor = new Contractor(user, Rut.parse("15876543-8"), DocumentType.FACTURA,
                InvoiceCurrency.CLP, new BigDecimal("35000"));
        sheet = new Timesheet(contractor, MONDAY);
    }

    private static Cell cell(Project p, int day, String hours) {
        return new Cell(p, MONDAY.plusDays(day), new BigDecimal(hours));
    }

    private static <T> T withId(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    @Test
    void weeksStartOnMonday() {
        assertThatThrownBy(() -> new Timesheet(null, MONDAY.plusDays(1)))
                .hasFieldOrPropertyWithValue("code", "timesheet.week-start");
    }

    @Test
    void savesCellsAndIgnoresZeros() {
        sheet.replaceEntries(List.of(cell(core, 0, "8"), cell(api, 0, "0"), cell(api, 1, "7.75")), assigned);

        assertThat(sheet.getEntries()).hasSize(2);
        assertThat(sheet.totalHours()).isEqualByComparingTo("15.75");
        assertThat(sheet.hoursOn(1L)).isEqualByComparingTo("8");
    }

    @Test
    void updatesExistingCellsInPlace() {
        sheet.replaceEntries(List.of(cell(core, 0, "8"), cell(core, 1, "8")), assigned);
        TimeEntry monday = sheet.getEntries().stream().filter(e -> e.getWorkDate().equals(MONDAY)).findFirst()
                .orElseThrow();

        sheet.replaceEntries(List.of(cell(core, 0, "6"), cell(api, 2, "4")), assigned);

        assertThat(sheet.getEntries()).hasSize(2).contains(monday);
        assertThat(monday.getHours()).isEqualByComparingTo("6");
    }

    @Test
    void rejectsBrokenRules() {
        assertCode(() -> sheet.replaceEntries(List.of(cell(core, 0, "7.1")), assigned), "timesheet.hours-invalid");
        assertCode(() -> sheet.replaceEntries(List.of(cell(core, 0, "16"), cell(api, 0, "8.25")), assigned),
                "timesheet.day-over-24");
        assertCode(() -> sheet.replaceEntries(List.of(cell(core, 7, "1")), assigned), "timesheet.date-outside-week");
        assertCode(() -> sheet.replaceEntries(List.of(cell(core, 0, "1")), Set.of(2L)),
                "timesheet.project-not-assigned");
        assertCode(() -> sheet.replaceEntries(List.of(cell(core, 0, "1"), cell(core, 0, "2")), assigned),
                "timesheet.duplicate-cell");
    }

    @Test
    void emptyWeekCannotBeSubmitted() {
        assertCode(() -> sheet.submit(NOW), "timesheet.empty");
    }

    @Test
    void submitOpensOneReviewPerProjectAndLocksTheWeek() {
        sheet.replaceEntries(List.of(cell(core, 0, "8"), cell(core, 1, "8"), cell(api, 2, "4")), assigned);
        sheet.submit(NOW);

        assertThat(sheet.getStatus()).isEqualTo(TimesheetStatus.SUBMITTED);
        assertThat(sheet.getSubmittedAt()).isEqualTo(NOW);
        assertThat(sheet.getReviews()).extracting(r -> r.getProject().getName()).containsExactly("Core", "API");
        assertThat(sheet.isEditable()).isFalse();
        assertCode(() -> sheet.replaceEntries(List.of(), assigned), "timesheet.not-editable");
    }

    @Test
    void weekIsApprovedOnlyWhenEveryProjectIs() {
        submitTwoProjects();
        sheet.decide(review(core), true, null, managerA, NOW);
        assertThat(sheet.getStatus()).isEqualTo(TimesheetStatus.SUBMITTED);

        sheet.decide(review(api), true, null, managerB, NOW);
        assertThat(sheet.getStatus()).isEqualTo(TimesheetStatus.APPROVED);
        assertThat(review(api).getDecidedBy()).isSameAs(managerB);
    }

    @Test
    void oneRejectionSendsTheWeekBackWithItsComment() {
        submitTwoProjects();
        assertCode(() -> sheet.decide(review(core), false, " ", managerA, NOW), "timesheet.comment-required");

        sheet.decide(review(core), false, "El martes fue feriado", managerA, NOW);

        assertThat(sheet.getStatus()).isEqualTo(TimesheetStatus.REJECTED);
        assertThat(sheet.isEditable()).isTrue();
        assertThat(review(core).getComment()).isEqualTo("El martes fue feriado");
        assertCode(() -> sheet.decide(review(core), true, null, managerA, NOW), "timesheet.review-closed");
    }

    @Test
    void fixingAndResubmittingReopensReviewsInPlace() {
        submitTwoProjects();
        TimesheetReview coreReview = review(core);
        sheet.decide(coreReview, false, "Revisa el martes", managerA, NOW);

        sheet.replaceEntries(List.of(cell(core, 0, "8")), assigned); // API hours removed
        assertThat(sheet.getStatus()).isEqualTo(TimesheetStatus.DRAFT);
        assertThat(review(core).getComment()).as("comment stays visible while fixing").isNotNull();

        sheet.submit(NOW.plusSeconds(60));

        assertThat(sheet.getReviews()).containsExactly(coreReview);
        assertThat(coreReview.getStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(coreReview.getComment()).isNull();
    }

    private void submitTwoProjects() {
        sheet.replaceEntries(List.of(cell(core, 0, "8"), cell(api, 1, "4")), assigned);
        sheet.submit(NOW);
    }

    private TimesheetReview review(Project project) {
        return sheet.getReviews().stream().filter(r -> r.getProject() == project).findFirst().orElseThrow();
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOf(TimesheetRuleException.class)
                .hasFieldOrPropertyWithValue("code", code);
    }
}
