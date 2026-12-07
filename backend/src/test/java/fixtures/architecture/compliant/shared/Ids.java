package fixtures.architecture.compliant.shared;

/** Shared code belongs to no feature and may be used by all. */
public final class Ids {

    private Ids() {}

    public static String normalize(String id) {
        return id.trim();
    }
}
