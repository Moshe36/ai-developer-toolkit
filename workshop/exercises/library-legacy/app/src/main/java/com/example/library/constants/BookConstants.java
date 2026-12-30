package com.example.library.constants;

public final class BookConstants {

    public static final int MIN_PUBLICATION_YEAR = 1000;
    public static final String FIELD_ISBN = "isbn";
    public static final String FIELD_PUBLICATION_YEAR = "publicationYear";
    public static final String ISBN_MESSAGE = "must be a valid ISBN-10 or ISBN-13";
    public static final String PUBLICATION_YEAR_MESSAGE = "must be a four-digit year that is not in the future";

    public static final String ENTITY_NAME = "Book";
    public static final String SEARCH_PARAM = "search";
    public static final String SEARCH_ESCAPE = "!";

    private BookConstants() {
    }
}
