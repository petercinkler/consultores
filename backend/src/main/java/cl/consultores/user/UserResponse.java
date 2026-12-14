package cl.consultores.user;

import java.util.List;

/** The signed-in user as the front end sees it. {@code roles} is a list so the contract can grow. */
public record UserResponse(Long id, String email, String displayName, List<Role> roles, boolean enabled) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), List.of(user.getRole()),
                user.isEnabled());
    }
}
