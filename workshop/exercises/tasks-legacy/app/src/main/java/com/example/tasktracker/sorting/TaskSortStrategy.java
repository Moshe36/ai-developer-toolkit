package com.example.tasktracker.sorting;

import java.util.Comparator;

import com.example.tasktracker.domain.Task;

public interface TaskSortStrategy {

    TaskSortField field();

    Comparator<Task> comparator(SortDirection direction);
}
