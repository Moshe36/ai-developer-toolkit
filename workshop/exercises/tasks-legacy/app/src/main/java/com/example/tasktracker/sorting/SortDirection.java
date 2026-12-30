package com.example.tasktracker.sorting;

import java.util.Locale;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.InvalidParameterException;

public enum SortDirection {

    ASC("asc"), DESC("desc");

    private final String wireName;

    SortDirection(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return wireName;
    }

    public static SortDirection parse(String raw) {
        if (raw == null) {
            return ASC;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (SortDirection direction : values()) {
            if (direction.wireName.equals(normalized)) {
                return direction;
            }
        }
        throw new InvalidParameterException("Parameter 'direction' must be one of asc, desc.",
                Constants.Fields.DIRECTION);
    }
}
