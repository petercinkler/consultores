package cl.consultores.shared.chile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import tools.jackson.databind.json.JsonMapper;

/** Runs the same vectors as the front end's rut.spec.ts (test-vectors/rut.json at the repo root). */
class RutTest {

    record Vectors(String description, List<Case> cases) {
    }

    record Case(String input, boolean valid, String normalized, String formatted, String error, String note) {
        @Override
        public String toString() {
            return "'" + input + "'" + (note != null ? " (" + note + ")" : "");
        }
    }

    static Stream<Case> vectors() {
        Vectors vectors = JsonMapper.shared().readValue(Path.of("../test-vectors/rut.json").toFile(), Vectors.class);
        return vectors.cases().stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("vectors")
    void sharedVector(Case c) {
        Rut.Result result = Rut.check(c.input());
        if (c.valid()) {
            assertThat(result).isInstanceOf(Rut.Result.Valid.class);
            Rut rut = Rut.parse(c.input());
            assertThat(rut.normalized()).isEqualTo(c.normalized());
            assertThat(rut.formatted()).isEqualTo(c.formatted());
        } else if ("rutCheckDigit".equals(c.error())) {
            assertThat(result).isInstanceOf(Rut.Result.BadCheckDigit.class);
        } else {
            assertThat(result).isInstanceOf(Rut.Result.BadFormat.class);
        }
    }

    @Test
    void constructorRefusesInvalidRuts() {
        assertThat(new Rut(12_345_678, '5').formatted()).isEqualTo("12.345.678-5");
        assertThatThrownBy(() -> new Rut(12_345_678, '4')).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rut(0, '0')).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nullIsMalformed() {
        assertThat(Rut.isValid(null)).isFalse();
        assertThat(Rut.tryParse(null)).isEmpty();
    }

    @Test
    void converterRoundTrips() {
        RutConverter converter = new RutConverter();
        assertThat(converter.convertToDatabaseColumn(Rut.parse("12.345.678-5"))).isEqualTo("12345678-5");
        assertThat(converter.convertToEntityAttribute("12345678-5")).isEqualTo(new Rut(12_345_678, '5'));
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
    }
}
