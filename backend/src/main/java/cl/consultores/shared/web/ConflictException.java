package cl.consultores.shared.web;

import org.springframework.http.HttpStatus;

/** 409: duplicates (a RUT already registered) or a state that forbids the action. */
public class ConflictException extends ApiException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
