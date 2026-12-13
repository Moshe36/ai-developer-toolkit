package com.example.library.isbn;

import java.util.regex.Pattern;

public class Isbn13Scheme implements IsbnScheme {

    private static final Pattern SHAPE = Pattern.compile("\\d{13}");

    @Override
    public String name() {
        return "ISBN-13";
    }

    @Override
    public int length() {
        return 13;
    }

    @Override
    public boolean accepts(String normalized) {
        if (normalized == null || !SHAPE.matcher(normalized).matches()) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 13; i++) {
            int digit = normalized.charAt(i) - '0';
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        return sum % 10 == 0;
    }
}
