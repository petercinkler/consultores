package cl.consultores.shared.chile;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class RutValidator implements ConstraintValidator<ValidRut, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        Rut.Result result = Rut.check(value);
        if (result instanceof Rut.Result.BadCheckDigit) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("{cl.consultores.rut.checkDigit}").addConstraintViolation();
        }
        return result instanceof Rut.Result.Valid;
    }
}
