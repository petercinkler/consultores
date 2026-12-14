package cl.consultores.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cl.consultores.user.AppUser;
import cl.consultores.user.Role;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");

    @Mock
    RefreshTokenRepository repository;

    RefreshTokenService service;
    AppUser user;

    @BeforeEach
    void setUp() {
        var properties = new AuthProperties(
                new AuthProperties.Jwt("test", Duration.ofMinutes(15), Duration.ofDays(7), null, null),
                new AuthProperties.RefreshCookie("refresh_token", "/api/v1/auth", true));
        service = new RefreshTokenService(repository, properties, Clock.fixed(NOW, ZoneOffset.UTC));
        user = new AppUser("contractor@demo.cl", "{noop}x", "María", Role.CONTRACTOR);
    }

    @Test
    void issueStoresOnlyTheHash() {
        var issued = service.issue(user);

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(saved.capture());
        assertThat(issued.value()).hasSizeGreaterThanOrEqualTo(43);
        assertThat(issued.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(issued.expiresAt());
        assertThat(RefreshTokenService.hash(issued.value())).hasSize(64).isNotEqualTo(issued.value());
    }

    @Test
    void rotateRevokesCurrentAndIssuesNextInSameFamily() {
        UUID family = UUID.randomUUID();
        RefreshToken current = token(family, NOW.plus(Duration.ofDays(1)));
        given(repository.findByTokenHash(RefreshTokenService.hash("raw"))).willReturn(Optional.of(current));

        var rotation = service.rotate("raw");

        assertThat(current.isRevoked()).isTrue();
        assertThat(rotation.user()).isSameAs(user);
        assertThat(rotation.refreshToken().value()).isNotEqualTo("raw");
        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getFamilyId()).isEqualTo(family);
    }

    @Test
    void reusingARotatedTokenRevokesTheWholeFamily() {
        UUID family = UUID.randomUUID();
        RefreshToken alreadyUsed = token(family, NOW.plus(Duration.ofDays(1)));
        alreadyUsed.revoke(NOW.minusSeconds(60));
        given(repository.findByTokenHash(any())).willReturn(Optional.of(alreadyUsed));

        assertThatThrownBy(() -> service.rotate("stolen")).isInstanceOf(InvalidRefreshTokenException.class);
        verify(repository).revokeFamily(family, NOW);
        verify(repository, never()).save(any());
    }

    @Test
    void expiredTokenIsRejected() {
        RefreshToken expired = token(UUID.randomUUID(), NOW);
        given(repository.findByTokenHash(any())).willReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.rotate("old")).isInstanceOf(InvalidRefreshTokenException.class);
        assertThat(expired.isRevoked()).isTrue();
    }

    @Test
    void disabledUserCannotRefresh() {
        user.disable();
        given(repository.findByTokenHash(any())).willReturn(Optional.of(token(UUID.randomUUID(), NOW.plusSeconds(60))));

        assertThatThrownBy(() -> service.rotate("raw")).isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void unknownTokenIsRejected() {
        given(repository.findByTokenHash(any())).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.rotate("nope")).isInstanceOf(InvalidRefreshTokenException.class);
    }

    private RefreshToken token(UUID family, Instant expiresAt) {
        return new RefreshToken(user, family, "hash", NOW.minus(Duration.ofDays(1)), expiresAt);
    }
}
