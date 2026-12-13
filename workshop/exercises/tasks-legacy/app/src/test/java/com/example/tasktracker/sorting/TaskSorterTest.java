package com.example.tasktracker.sorting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.priority.ConfiguredTaskPriorityPolicy;
import com.example.tasktracker.config.RuleProperties;

class TaskSorterTest {

    private final TaskSorter sorter = TaskSorter
            .withDefaults(new ConfiguredTaskPriorityPolicy(new RuleProperties(null)));

    private static Task task(long id, long createdSecond, Instant due, TaskPriority priority) {
        Task task = new Task();
        task.setId(id);
        task.setCreatedAt(Instant.ofEpochSecond(createdSecond));
        task.setDueDate(due);
        task.setPriority(priority);
        return task;
    }

    private static List<Long> ids(List<Task> tasks) {
        return tasks.stream().map(Task::getId).toList();
    }

    @Test
    void legacyTasksWithoutPriorityCountAsMedium() {
        List<Task> tasks = List.of(task(1, 1, null, null), task(2, 2, null, TaskPriority.LOW),
                task(3, 3, null, TaskPriority.MEDIUM), task(4, 4, null, TaskPriority.HIGH));

        assertThat(ids(sorter.sort(tasks, TaskSort.parse("priority", "asc")))).containsExactly(2L, 1L, 3L, 4L);
        assertThat(ids(sorter.sort(tasks, TaskSort.parse("priority", "desc")))).containsExactly(4L, 1L, 3L, 2L);
    }

    @Test
    void nullSortFallsBackToCreationOrder() {
        List<Task> tasks = List.of(task(2, 2, null, null), task(1, 1, null, null));

        assertThat(ids(sorter.sort(tasks, null))).containsExactly(1L, 2L);
    }

    @Test
    void parsingIsCaseInsensitiveAndRejectsUnknownValues() {
        assertThat(TaskSort.parse("DueDate", "DESC"))
                .isEqualTo(new TaskSort(TaskSortField.DUE_DATE, SortDirection.DESC));
        assertThat(TaskSort.parse(null, null)).isEqualTo(TaskSort.DEFAULT);
        assertThatThrownBy(() -> TaskSort.parse("title", null)).isInstanceOf(InvalidParameterException.class)
                .extracting("field").isEqualTo("sort");
        assertThatThrownBy(() -> TaskSort.parse(null, "sideways")).isInstanceOf(InvalidParameterException.class)
                .extracting("field").isEqualTo("direction");
    }
}
