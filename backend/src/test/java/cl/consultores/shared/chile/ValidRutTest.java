package cl.consultores.shared.chile;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class ValidRutTest {

    record Client(@ValidRut String rut) {
    }

    static ValidatorFactory factory;
    static Validator validator;

    @BeforeAll
    static void setUp() {
        Locale.setDefault(Locale.ENGLISH);
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void acceptsValidAndNull() {
        assertThat(validator.validate(new Client("12.345.678-5"))).isEmpty();
        assertThat(validator.validate(new Client(null))).isEmpty();
    }

    @Test
    void explainsWhichPartIsWrong() {
        Set<ConstraintViolation<Client>> format = validator.validate(new Client("12.3A5"));
        Set<ConstraintViolation<Client>> checkDigit = validator.validate(new Client("12.345.678-0"));
        assertThat(format).singleElement().extracting(ConstraintViolation::getMessage).asString().contains("valid RUT");
        assertThat(checkDigit).singleElement().extracting(ConstraintViolation::getMessage).asString().contains("check digit");
    }
}
