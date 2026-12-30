package com.example.library.isbn;

import java.util.Locale;

public final class IsbnUtils {

    private static final IsbnSchemeRegistry REGISTRY = IsbnSchemeRegistryFactory.createDefault();

    private IsbnUtils() {
    }

    /** Removes hyphens and whitespace and upper-cases a trailing check character; null stays null. */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    public static boolean isValid(String raw) {
        String normalized = normalize(raw);
        if (normalized == null) {
            return false;
        }
        return REGISTRY.forLength(normalized.length()).map(scheme -> scheme.accepts(normalized)).orElse(false);
    }
}
