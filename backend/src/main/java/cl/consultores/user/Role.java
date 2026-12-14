package cl.consultores.user;

public enum Role {
    ADMIN,
    MANAGER,
    CONTRACTOR;

    /** Spring Security authority name, e.g. {@code ROLE_ADMIN}. */
    public String authority() {
        return "ROLE_" + name();
    }
}
