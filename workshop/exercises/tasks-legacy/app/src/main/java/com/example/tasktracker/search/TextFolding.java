package com.example.tasktracker.search;

import java.util.Locale;

public final class TextFolding {

    private TextFolding() {
    }

    public static String fold(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }
}
