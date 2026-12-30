package com.example.tasktracker.sorting;

import java.util.Comparator;

import com.example.tasktracker.domain.Task;

final class TaskTieBreakers {

    static final Comparator<Task> OLDEST_FIRST = Comparator.comparing(Task::getCreatedAt)
            .thenComparing(Task::getId);

    static final Comparator<Task> ID_ASCENDING = Comparator.comparing(Task::getId,
            Comparator.nullsLast(Comparator.<Long>naturalOrder()));

    static final Comparator<Task> ID_DESCENDING = Comparator.comparing(Task::getId,
            Comparator.nullsLast(Comparator.<Long>reverseOrder()));

    private TaskTieBreakers() {
    }
}
