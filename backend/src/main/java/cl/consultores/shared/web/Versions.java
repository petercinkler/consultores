package cl.consultores.shared.web;

/**
 * Optimistic locking for edits that round-trip through a form: the client sends back the version
 * it loaded, and a stale one is refused. The version is required. Without it the check could not
 * tell a stale edit from a fresh one, and an older client would overwrite newer data silently.
 */
public final class Versions {

    private Versions() {
    }

    /**
     * @throws BadRequestException when the client sent no version
     * @throws ConflictException   when someone else saved the record after the client loaded it
     */
    public static void check(Long expected, long actual) {
        if (expected == null) {
            throw new BadRequestException("version.required",
                    "Send the version you loaded (current version is " + actual + ")");
        }
        if (expected != actual) {
            throw new ConflictException("conflict.stale",
                    "The record was changed by someone else (version " + actual + ", you had " + expected + ")");
        }
    }
}
