package bench.core;

public enum DbKind {
    H2, PG;

    public static DbKind of(String s) {
        return valueOf(s.toUpperCase());
    }
}
