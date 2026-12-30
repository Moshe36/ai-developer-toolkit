package com.example.library.isbn;

public interface IsbnScheme {

    String name();

    int length();

    /** Expects an already normalized value (no hyphens or spaces, upper case). */
    boolean accepts(String normalized);
}
