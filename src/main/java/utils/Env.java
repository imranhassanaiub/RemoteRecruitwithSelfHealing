package utils;

public class Env {

    private Env() {
    }

    /** Environment variable if set, otherwise the fallback. Unset CI secrets arrive as "", so blank counts as unset. */
    public static String get(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
}
