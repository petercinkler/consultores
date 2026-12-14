package cl.consultores.shared.web;

import org.springframework.http.HttpStatus;

/** 422: the request is well formed but breaks a business rule (e.g. more than 24 h in a day). */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String code, String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, code, message);
    }
}
