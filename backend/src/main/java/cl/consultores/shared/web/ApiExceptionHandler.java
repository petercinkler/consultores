package cl.consultores.shared.web;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import cl.consultores.auth.InvalidRefreshTokenException;

/**
 * Every error leaves the API as an RFC 9457 problem with a stable {@code code} property.
 * The front end translates codes (ES/EN); the English {@code detail} is for developers only.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    public static final String CODE = "code";

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
        problem.setTitle("Validation failed");
        problem.setProperty(CODE, "validation");
        List<FieldViolation> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(ApiExceptionHandler::toViolation)
                .toList();
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail authentication(AuthenticationException ex) {
        String code;
        if (ex instanceof BadCredentialsException || ex instanceof AccountStatusException) {
            // One answer for wrong password, unknown e-mail and disabled account: nothing to enumerate.
            code = "auth.invalid-credentials";
        } else if (ex instanceof InvalidRefreshTokenException) {
            code = "auth.invalid-refresh-token";
        } else {
            code = "auth.unauthorized";
        }
        return unauthorized(code);
    }

    public static ProblemDetail unauthorized(String code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Authentication required or failed");
        problem.setTitle("Unauthorized");
        problem.setProperty(CODE, code);
        return problem;
    }

    @ExceptionHandler(ApiException.class)
    ProblemDetail api(ApiException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.status(), ex.getMessage());
        problem.setProperty(CODE, ex.code());
        return problem;
    }

    /** Two users saved the same record; JPA's @Version caught it. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail staleObject(ObjectOptimisticLockingFailureException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The record was changed by someone else");
        problem.setProperty(CODE, "conflict.stale");
        return problem;
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accessDenied(AccessDeniedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Your role does not allow this action");
        problem.setTitle("Forbidden");
        problem.setProperty(CODE, "auth.forbidden");
        return problem;
    }

    private static FieldViolation toViolation(FieldError error) {
        return new FieldViolation(error.getField(), error.getCode(), error.getDefaultMessage());
    }

    /** {@code code} is the constraint name (NotBlank, Email, Rut…), used as the translation key. */
    public record FieldViolation(String field, String code, String message) {
    }
}
