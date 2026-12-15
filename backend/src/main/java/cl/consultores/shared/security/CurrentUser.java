package cl.consultores.shared.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** The signed-in user's id, taken from the access token's {@code sub} claim. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static long id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            return Long.parseLong(token.getToken().getSubject());
        }
        throw new AuthenticationCredentialsNotFoundException("No signed-in user");
    }

    /** Whether the signed-in user has the role, given without the {@code ROLE_} prefix. */
    public static boolean hasRole(String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }
}
