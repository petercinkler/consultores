package cl.consultores.uf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UfServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-14T15:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    @Mock
    UfValueRepository repository;

    FakeProvider provider = new FakeProvider();
    UfService service;

    @BeforeEach
    void setUp() {
        var properties = new UfProperties(new UfProperties.Cmf(null, "x"), new UfProperties.Mindicador(true, "x"),
                Duration.ofSeconds(3), Duration.ofMinutes(10));
        service = new UfService(repository, List.of(provider), properties, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void realCachedValueIsFinal() {
        given(repository.findById(TODAY)).willReturn(Optional.of(value("41000.10", UfSource.CMF)));

        assertThat(service.valueOn(TODAY).getValue()).isEqualByComparingTo("41000.10");
        assertThat(provider.calls).isEmpty();
    }

    @Test
    void providerAnswerReplacesDemoValueAndIsCached() {
        given(repository.findById(TODAY)).willReturn(Optional.of(value("40000.00", UfSource.DEMO)));
        given(repository.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        provider.answer = new BigDecimal("41000.10");

        UfValue result = service.valueOn(TODAY);

        assertThat(result.getSource()).isEqualTo(UfSource.MINDICADOR);
        assertThat(result.getValue()).isEqualByComparingTo("41000.10");
    }

    @Test
    void offlineFallsBackToDemoAndStopsAskingForAWhile() {
        given(repository.findById(any())).willReturn(Optional.of(value("40000.00", UfSource.DEMO)));

        assertThat(service.valueOn(TODAY).getSource()).isEqualTo(UfSource.DEMO);
        assertThat(service.valueOn(TODAY.minusDays(1)).getSource()).isEqualTo(UfSource.DEMO);
        assertThat(provider.calls).as("second lookup skips the providers that just failed").hasSize(1);
    }

    @Test
    void unknownDayFailsWithTranslatableCode() {
        given(repository.findById(TODAY)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.valueOn(TODAY))
                .isInstanceOf(UfUnavailableException.class)
                .extracting(e -> ((UfUnavailableException) e).code()).isEqualTo("uf.unavailable");
    }

    @Test
    void farFutureIsNotAskedFor() {
        LocalDate future = TODAY.plusDays(90);
        given(repository.findById(future)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.valueOn(future)).isInstanceOf(UfUnavailableException.class);
        assertThat(provider.calls).isEmpty();
    }

    private static UfValue value(String value, UfSource source) {
        return new UfValue(TODAY, new BigDecimal(value), source, NOW);
    }

    static class FakeProvider implements UfRateProvider {
        BigDecimal answer;
        final List<LocalDate> calls = new ArrayList<>();

        @Override
        public UfSource source() {
            return UfSource.MINDICADOR;
        }

        @Override
        public Optional<BigDecimal> fetch(LocalDate date) {
            calls.add(date);
            return Optional.ofNullable(answer);
        }
    }
}
