package com.example.library.popular;

public final class PopularBooksConstants {

    public static final String PATH = "/books/popular";
    public static final String PARAM_START = "start";
    public static final String PARAM_END = "end";
    public static final String FIELD_START = "start";
    public static final String START_AFTER_END_RULE = "must not be after 'end'";
    public static final String PROPERTY_PREFIX = "library.popular";
    public static final String V2_ENABLED_PROPERTY = "library.popular.v2-enabled";
    public static final int DEFAULT_RANGE_DAYS = 30;
    public static final String DEFAULT_TIMER_NAME = "popular-books-report";

    private PopularBooksConstants() {
    }
}
