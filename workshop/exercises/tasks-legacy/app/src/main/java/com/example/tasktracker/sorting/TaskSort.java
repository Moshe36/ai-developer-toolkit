package com.example.tasktracker.sorting;

public record TaskSort(TaskSortField field, SortDirection direction) {

    public static final TaskSort DEFAULT = new TaskSort(TaskSortField.CREATED_AT, SortDirection.ASC);

    public TaskSort {
        field = field == null ? TaskSortField.CREATED_AT : field;
        direction = direction == null ? SortDirection.ASC : direction;
    }

    public static TaskSort parse(String sort, String direction) {
        return new TaskSort(TaskSortField.parse(sort), SortDirection.parse(direction));
    }
}
