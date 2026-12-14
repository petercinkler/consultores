package cl.consultores.user;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only user list. Protected twice: by the /api/v1/admin/** URL rule and by @PreAuthorize. */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
class AdminUserController {

    private final AppUserRepository users;

    AdminUserController(AppUserRepository users) {
        this.users = users;
    }

    @GetMapping
    List<UserResponse> list() {
        return users.findAll(Sort.by("displayName")).stream().map(UserResponse::from).toList();
    }
}
