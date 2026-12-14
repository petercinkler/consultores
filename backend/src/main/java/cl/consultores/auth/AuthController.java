package cl.consultores.auth;

import java.time.Clock;
import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.consultores.shared.web.ApiExceptionHandler;
import cl.consultores.user.AppUserRepository;
import cl.consultores.user.UserResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private final AuthService auth;
    private final AppUserRepository users;
    private final AuthProperties.RefreshCookie cookie;
    private final Clock clock;

    AuthController(AuthService auth, AppUserRepository users, AuthProperties properties, Clock clock) {
        this.auth = auth;
        this.users = users;
        this.cookie = properties.refreshCookie();
        this.clock = clock;
    }

    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return withSession(auth.login(request.email(), request.password()));
    }

    @PostMapping("/refresh")
    ResponseEntity<?> refresh(@CookieValue(name = "${app.security.refresh-cookie.name:refresh_token}",
            required = false) String refreshToken) {
        try {
            return withSession(auth.refresh(refreshToken));
        } catch (InvalidRefreshTokenException e) {
            // Answer 401 and drop the useless cookie in the same response.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .header(HttpHeaders.SET_COOKIE, clearCookie().toString())
                    .body(ApiExceptionHandler.unauthorized("auth.invalid-refresh-token"));
        }
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@CookieValue(name = "${app.security.refresh-cookie.name:refresh_token}",
            required = false) String refreshToken) {
        auth.logout(refreshToken);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, clearCookie().toString()).build();
    }

    @GetMapping("/me")
    UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return users.findById(Long.valueOf(jwt.getSubject()))
                .map(UserResponse::from)
                .orElseThrow(() -> new InvalidRefreshTokenException("User no longer exists"));
    }

    private ResponseEntity<TokenResponse> withSession(AuthService.Session session) {
        ResponseCookie refreshCookie = ResponseCookie.from(cookie.name(), session.refreshToken().value())
                .httpOnly(true)
                .secure(cookie.secure())
                .sameSite("Strict")
                .path(cookie.path())
                .maxAge(Duration.between(clock.instant(), session.refreshToken().expiresAt()))
                .build();
        long expiresIn = Duration.between(clock.instant(), session.accessToken().expiresAt()).toSeconds();
        var body = new TokenResponse(session.accessToken().value(), "Bearer", expiresIn,
                UserResponse.from(session.user()));
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, refreshCookie.toString()).body(body);
    }

    private ResponseCookie clearCookie() {
        return ResponseCookie.from(cookie.name(), "")
                .httpOnly(true)
                .secure(cookie.secure())
                .sameSite("Strict")
                .path(cookie.path())
                .maxAge(0)
                .build();
    }

    record LoginRequest(@NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 200) String password) {
    }

    /** The refresh token is deliberately absent: it only travels in the HttpOnly cookie. */
    record TokenResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
    }
}
