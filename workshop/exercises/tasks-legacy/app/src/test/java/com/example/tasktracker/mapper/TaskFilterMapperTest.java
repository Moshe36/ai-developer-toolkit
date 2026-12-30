package com.example.tasktracker.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.service.TaskFilter;

class TaskFilterMapperTest {

    private final TaskFilterMapper mapper = new TaskFilterMapper();

    @Test
    void mapsAllParameters() {
        assertThat(mapper.toFilter(TaskStatus.DONE, 3L, null))
                .isEqualTo(new TaskFilter(TaskStatus.DONE, 3L, false));
    }

    @Test
    void nullAndFalseUnassignedMeanNotUnassigned() {
        assertThat(mapper.toFilter(null, null, null).unassigned()).isFalse();
        assertThat(mapper.toFilter(null, null, false).unassigned()).isFalse();
        assertThat(mapper.toFilter(null, null, true).unassigned()).isTrue();
    }

    @Test
    void overdueNullAndFalseMeanNotOverdue() {
        assertThat(mapper.toFilter(null, null, null, null).overdue()).isFalse();
        assertThat(mapper.toFilter(null, null, null, false).overdue()).isFalse();
        assertThat(mapper.toFilter(null, null, null, true).overdue()).isTrue();
    }

    @Test
    void mapsPriority() {
        assertThat(mapper.toFilter(null, null, null, null, com.example.tasktracker.domain.TaskPriority.HIGH).priority())
                .isEqualTo(com.example.tasktracker.domain.TaskPriority.HIGH);
        assertThat(mapper.toFilter(null, null, null, null).priority()).isNull();
    }

    @Test
    void mapsSortAndDefaultsToCreationOrder() {
        assertThat(mapper.toFilter(null, null, null, null, null, "priority", "desc").sort())
                .isEqualTo(new com.example.tasktracker.sorting.TaskSort(
                        com.example.tasktracker.sorting.TaskSortField.PRIORITY,
                        com.example.tasktracker.sorting.SortDirection.DESC));
        assertThat(mapper.toFilter(null, null, null, null, null, null, null).sort())
                .isEqualTo(com.example.tasktracker.sorting.TaskSort.DEFAULT);
    }

    @Test
    void mapsSearchTextAndTreatsBlankAsNoSearch() {
        assertThat(mapper.toFilter(null, null, null, null, null, null, null, "Docs").search()).isEqualTo("Docs");
        assertThat(mapper.toFilter(null, null, null, null, null, null, null, "   ").search()).isNull();
        assertThat(mapper.toFilter(null, null, null, null, null, null, null, null).search()).isNull();
    }
}
