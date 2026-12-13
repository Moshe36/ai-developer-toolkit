package com.example.tasktracker.common;

import java.util.Locale;

public final class EmailUtils {

    private EmailUtils() {
    }

    public static String toKey(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
