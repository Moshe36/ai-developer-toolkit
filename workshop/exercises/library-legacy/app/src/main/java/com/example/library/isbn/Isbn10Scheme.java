package com.example.library.isbn;

import java.util.regex.Pattern;

public class Isbn10Scheme implements IsbnScheme {

    private static final Pattern SHAPE = Pattern.compile("\\d{9}[\\dX]");

    @Override
    public String name() {
        return "ISBN-10";
    }

    @Override
    public int length() {
        return 10;
    }

    @Override
    public boolean accepts(String normalized) {
        if (normalized == null || !SHAPE.matcher(normalized).matches()) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            char c = normalized.charAt(i);
            int digit = c == 'X' ? 10 : c - '0';
            sum += digit * (10 - i);
        }
        return sum % 11 == 0;
    }
}
