package cl.consultores.shared.web;

import org.springframework.http.HttpStatus;

/** 400: the request is missing something every correct client sends (e.g. the version it loaded). */
public class BadRequestException extends ApiException {

    public BadRequestException(String code, String message) {
        super(HttpStatus.BAD_REQUEST, code, message);
    }
}
