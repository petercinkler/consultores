package cl.consultores.shared.web;

/** Optimistic locking for edits that round-trip through a form. */
public final class Versions {

    private Versions() {
    }

    /** @throws ConflictException when someone else saved the record after the client loaded it */
    public static void check(Long expected, long actual) {
        if (expected != null && expected != actual) {
            throw new ConflictException("conflict.stale",
                    "The record was changed by someone else (version " + actual + ", you had " + expected + ")");
        }
    }
}
