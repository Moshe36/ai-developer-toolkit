package com.example.library.search;

public record BookSearchCriteria(String term) {

    public static BookSearchCriteria none() {
        return new BookSearchCriteria(null);
    }

    public static BookSearchCriteria of(String rawTerm) {
        if (rawTerm == null || rawTerm.isBlank()) {
            return none();
        }
        return new BookSearchCriteria(rawTerm.strip());
    }

    public boolean isEmpty() {
        return term == null;
    }
}
