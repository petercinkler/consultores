package cl.consultores.auth;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import cl.consultores.auth.AccessTokenService.AccessToken;
import cl.consultores.auth.RefreshTokenService.IssuedRefreshToken;
import cl.consultores.user.AppUser;
import cl.consultores.user.AppUserRepository;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final AppUserRepository users;
    private final AccessTokenService accessTokens;
    private final RefreshTokenService refreshTokens;

    AuthService(AuthenticationManager authenticationManager, AppUserRepository users,
            AccessTokenService accessTokens, RefreshTokenService refreshTokens) {
        this.authenticationManager = authenticationManager;
        this.users = users;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
    }

    /** @throws org.springframework.security.core.AuthenticationException on bad credentials */
    public Session login(String email, String password) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(AppUser.normalizeEmail(email), password));
        AppUserPrincipal principal = (AppUserPrincipal) authentication.getPrincipal();
        AppUser user = users.findById(principal.id()).orElseThrow();
        return new Session(user, accessTokens.issue(user), refreshTokens.issue(user));
    }

    public Session refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new InvalidRefreshTokenException("No refresh token");
        }
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(rawRefreshToken);
        return new Session(rotation.user(), accessTokens.issue(rotation.user()), rotation.refreshToken());
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokens.revokeSession(rawRefreshToken);
        }
    }

    public record Session(AppUser user, AccessToken accessToken, IssuedRefreshToken refreshToken) {
    }
}
