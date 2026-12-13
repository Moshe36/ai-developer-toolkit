package com.example.library.isbn;

import java.util.List;

public final class IsbnSchemeRegistryFactory {

    private static final IsbnSchemeRegistry DEFAULT = new IsbnSchemeRegistry(
            List.of(new Isbn10Scheme(), new Isbn13Scheme()));

    private IsbnSchemeRegistryFactory() {
    }

    public static IsbnSchemeRegistry createDefault() {
        return DEFAULT;
    }
}
