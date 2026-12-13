package com.example.tasktracker.sorting;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.InvalidParameterException;

public enum TaskSortField {

    DUE_DATE(Constants.Fields.DUE_DATE), PRIORITY(Constants.Fields.PRIORITY), CREATED_AT(Constants.Fields.CREATED_AT);

    private final String wireName;

    TaskSortField(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return wireName;
    }

    public static TaskSortField parse(String raw) {
        if (raw == null) {
            return CREATED_AT;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (TaskSortField field : values()) {
            if (field.wireName.toLowerCase(Locale.ROOT).equals(normalized)) {
                return field;
            }
        }
        throw new InvalidParameterException("Parameter 'sort' must be one of "
                + Arrays.stream(values()).map(TaskSortField::wireName).collect(Collectors.joining(", ")) + ".",
                Constants.Fields.SORT);
    }
}
