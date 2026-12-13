package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.web.dto.TaskCountsView;

class TaskCountsCalculatorTest {

    private final TaskCountsCalculator calculator = new TaskCountsCalculator(
            (dueDate, status) -> dueDate != null && status != TaskStatus.DONE);

    private Task task(TaskStatus status, Member assignee, Instant due) {
        Task task = new Task();
        task.setStatus(status);
        task.setAssignee(assignee);
        task.setDueDate(due);
        return task;
    }

    @Test
    void noTasksGiveZeroForEveryStatus() {
        TaskCountsView view = calculator.calculate(List.of());
        assertThat(view.byStatus()).containsOnlyKeys(TaskStatus.values());
        assertThat(view.byStatus().values()).containsOnly(0L);
        assertThat(view.unassigned()).isZero();
        assertThat(view.overdue()).isZero();
    }

    @Test
    void countsPerStatusUnassignedAndOverdue() {
        Member member = new Member();
        TaskCountsView view = calculator.calculate(List.of(
                task(TaskStatus.TODO, null, Instant.EPOCH),
                task(TaskStatus.TODO, member, null),
                task(TaskStatus.DONE, member, Instant.EPOCH)));
        assertThat(view.byStatus().get(TaskStatus.TODO)).isEqualTo(2L);
        assertThat(view.byStatus().get(TaskStatus.IN_PROGRESS)).isZero();
        assertThat(view.byStatus().get(TaskStatus.DONE)).isEqualTo(1L);
        assertThat(view.unassigned()).isEqualTo(1L);
        assertThat(view.overdue()).isEqualTo(1L);
    }
}
