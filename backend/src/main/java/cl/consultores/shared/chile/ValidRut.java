package cl.consultores.shared.chile;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Bean Validation for RUT strings. {@code null} counts as valid (combine with {@code @NotBlank}).
 * In API errors the field's {@code code} is {@code ValidRut}; the English message says whether the
 * format or the check digit is wrong.
 */
@Documented
@Constraint(validatedBy = RutValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.TYPE_USE })
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidRut {

    String message() default "{cl.consultores.rut.invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
