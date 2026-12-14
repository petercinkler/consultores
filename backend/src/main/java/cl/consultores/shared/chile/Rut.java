package cl.consultores.shared.chile;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A valid Chilean RUT (Rol Único Tributario). Instances are always valid and normalized: body
 * without leading zeros, upper-case check digit. Parsing accepts the usual ways people type it:
 * {@code 12.345.678-5}, {@code 12345678-5}, {@code 123456785}, with spaces or a lower-case k.
 *
 * <p>The check digit is modulo 11: multiply the body's digits from the right by 2, 3, 4, 5, 6, 7,
 * 2, 3…, sum, and take {@code 11 − (sum mod 11)}; 11 becomes {@code 0} and 10 becomes {@code K}.
 */
public record Rut(int body, char checkDigit) {

    public static final int MAX_BODY = 99_999_999;
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final Pattern SEPARATORS = Pattern.compile("[.\\s]");

    public Rut {
        if (body < 1 || body > MAX_BODY) {
            throw new IllegalArgumentException("RUT body out of range: " + body);
        }
        checkDigit = Character.toUpperCase(checkDigit);
        if (checkDigit != checkDigitOf(body)) {
            throw new IllegalArgumentException("Wrong RUT check digit for " + body + ": " + checkDigit);
        }
    }

    /** @throws IllegalArgumentException with a message saying whether the format or the check digit is wrong */
    public static Rut parse(String input) {
        Result result = check(input);
        return switch (result) {
            case Result.Valid valid -> valid.rut();
            case Result.BadFormat bad -> throw new IllegalArgumentException("Not a RUT: '" + input + "'");
            case Result.BadCheckDigit bad -> throw new IllegalArgumentException("Wrong RUT check digit: '" + input + "'");
        };
    }

    public static Optional<Rut> tryParse(String input) {
        return check(input) instanceof Result.Valid valid ? Optional.of(valid.rut()) : Optional.empty();
    }

    public static boolean isValid(String input) {
        return check(input) instanceof Result.Valid;
    }

    /** Distinguishes a malformed input from a well-formed one with the wrong check digit. */
    public static Result check(String input) {
        if (input == null) {
            return new Result.BadFormat();
        }
        String compact = SEPARATORS.matcher(input).replaceAll("");
        String bodyText;
        String dvText;
        int hyphen = compact.indexOf('-');
        if (hyphen >= 0) {
            if (hyphen != compact.lastIndexOf('-')) {
                return new Result.BadFormat();
            }
            bodyText = compact.substring(0, hyphen);
            dvText = compact.substring(hyphen + 1);
        } else {
            if (compact.length() < 2) {
                return new Result.BadFormat();
            }
            bodyText = compact.substring(0, compact.length() - 1);
            dvText = compact.substring(compact.length() - 1);
        }
        if (dvText.length() != 1 || !DIGITS.matcher(bodyText).matches()) {
            return new Result.BadFormat();
        }
        char dv = dvText.toUpperCase(Locale.ROOT).charAt(0);
        if (dv != 'K' && !Character.isDigit(dv)) {
            return new Result.BadFormat();
        }
        String significant = bodyText.replaceFirst("^0+", "");
        if (significant.isEmpty() || significant.length() > 8) {
            return new Result.BadFormat();
        }
        int body = Integer.parseInt(significant);
        if (dv != checkDigitOf(body)) {
            return new Result.BadCheckDigit();
        }
        return new Result.Valid(new Rut(body, dv));
    }

    public static char checkDigitOf(int body) {
        int sum = 0;
        int weight = 2;
        for (int rest = body; rest > 0; rest /= 10) {
            sum += (rest % 10) * weight;
            weight = weight == 7 ? 2 : weight + 1;
        }
        int dv = 11 - (sum % 11);
        return switch (dv) {
            case 11 -> '0';
            case 10 -> 'K';
            default -> (char) ('0' + dv);
        };
    }

    /** Storage and API form: {@code 12345678-5}. */
    public String normalized() {
        return body + "-" + checkDigit;
    }

    /** Display form: {@code 12.345.678-5}. */
    public String formatted() {
        return String.format(Locale.ROOT, "%,d", body).replace(',', '.') + "-" + checkDigit;
    }

    @Override
    public String toString() {
        return normalized();
    }

    public sealed interface Result {
        record Valid(Rut rut) implements Result {
        }

        record BadFormat() implements Result {
        }

        record BadCheckDigit() implements Result {
        }
    }
}
