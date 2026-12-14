package cl.consultores.auth;

import org.springframework.security.core.AuthenticationException;

/** Missing, unknown, expired, revoked or reused refresh token. The client must log in again. */
public class InvalidRefreshTokenException extends AuthenticationException {

    public InvalidRefreshTokenException(String message) {
        super(message);
    }
}
