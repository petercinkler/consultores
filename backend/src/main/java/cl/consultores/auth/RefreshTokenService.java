package cl.consultores.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.consultores.user.AppUser;

/**
 * Opaque refresh tokens with rotation and reuse detection.
 *
 * <ul>
 * <li>Each refresh revokes the presented token and issues a new one in the same family.</li>
 * <li>Presenting a token that was already rotated means it was copied: the whole family is
 * revoked, which logs out both the thief and the real user.</li>
 * <li>Only SHA-256 hashes are stored; a database leak does not yield usable tokens.</li>
 * </ul>
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository tokens;
    private final AuthProperties.Jwt properties;
    private final Clock clock;

    RefreshTokenService(RefreshTokenRepository tokens, AuthProperties properties, Clock clock) {
        this.tokens = tokens;
        this.properties = properties.jwt();
        this.clock = clock;
    }

    @Transactional
    public IssuedRefreshToken issue(AppUser user) {
        return issue(user, UUID.randomUUID());
    }

    /** Failures still commit, so revocations caused by a bad token are kept. */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Rotation rotate(String rawToken) {
        Instant now = clock.instant();
        RefreshToken current = tokens.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new InvalidRefreshTokenException("Unknown refresh token"));

        if (current.isRevoked()) {
            int revoked = tokens.revokeFamily(current.getFamilyId(), now);
            log.warn("Refresh token reuse detected for user {}; revoked {} token(s) in family {}",
                    current.getUser().getId(), revoked, current.getFamilyId());
            throw new InvalidRefreshTokenException("Refresh token reuse detected");
        }
        if (current.isExpired(now) || !current.getUser().isEnabled()) {
            current.revoke(now);
            throw new InvalidRefreshTokenException("Refresh token expired or user disabled");
        }

        current.revoke(now);
        AppUser user = current.getUser();
        return new Rotation(user, issue(user, current.getFamilyId()));
    }

    /** Logout: ends this login session (the token's family); other devices stay signed in. */
    @Transactional
    public void revokeSession(String rawToken) {
        tokens.findByTokenHash(hash(rawToken))
                .ifPresent(token -> tokens.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    private IssuedRefreshToken issue(AppUser user, UUID familyId) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.refreshTokenTtl());
        String raw = newRawToken();
        tokens.save(new RefreshToken(user, familyId, hash(raw), now, expiresAt));
        return new IssuedRefreshToken(raw, expiresAt);
    }

    private static String newRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public record IssuedRefreshToken(String value, Instant expiresAt) {
    }

    public record Rotation(AppUser user, IssuedRefreshToken refreshToken) {
    }
}
