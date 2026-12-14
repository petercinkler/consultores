package cl.consultores.shared.web;

import org.springframework.http.HttpStatus;

/**
 * Base for business errors that should reach the client as a problem with a stable {@code code}
 * (translated by the front end). {@link ApiExceptionHandler} renders them.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
