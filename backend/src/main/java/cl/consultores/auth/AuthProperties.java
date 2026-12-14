package cl.consultores.auth;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("app.security")
public record AuthProperties(@DefaultValue Jwt jwt, @DefaultValue RefreshCookie refreshCookie) {

    /**
     * @param privateKey PKCS#8 PEM. When this and {@code publicKey} are blank, a key pair is generated
     *                   at startup: fine for local work, but tokens then die with every restart.
     * @param publicKey  X.509 (SubjectPublicKeyInfo) PEM.
     */
    public record Jwt(
            @DefaultValue("consultores") String issuer,
            @DefaultValue("15m") Duration accessTokenTtl,
            @DefaultValue("7d") Duration refreshTokenTtl,
            String privateKey,
            String publicKey) {
    }

    /** The refresh token travels only in this HttpOnly cookie, scoped to the auth endpoints. */
    public record RefreshCookie(
            @DefaultValue("refresh_token") String name,
            @DefaultValue("/api/v1/auth") String path,
            @DefaultValue("true") boolean secure) {
    }
}
