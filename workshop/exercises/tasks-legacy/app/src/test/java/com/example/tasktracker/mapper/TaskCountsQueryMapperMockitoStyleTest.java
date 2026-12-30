package com.example.tasktracker.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.service.TaskCountsQuery;

class TaskCountsQueryMapperMockitoStyleTest {

    private final TaskCountsQueryMapper mapper = new TaskCountsQueryMapper();

    @Test
    void nullAssigneeGivesQueryForAllTasks() {
        assertThat(mapper.toQuery(null)).isEqualTo(new TaskCountsQuery(null));
    }

    @Test
    void assigneeIdIsCarriedIntoTheQuery() {
        assertThat(mapper.toQuery(12L).assigneeId()).isEqualTo(12L);
    }
}
