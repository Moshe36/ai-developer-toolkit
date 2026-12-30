package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.rules.OverduePolicy;
import com.example.tasktracker.web.dto.TaskCountsView;

class TaskCountsCalculatorMockitoTest extends AbstractTaskReportMockitoTest {

    @Mock
    private OverduePolicy overduePolicy;

    @Test
    void emptyListNeverAsksThePolicyAndCountsZeroPerStatus() {
        TaskCountsView view = new TaskCountsCalculator(overduePolicy).calculate(List.of());

        assertThat(view.byStatus()).containsOnlyKeys(TaskStatus.values());
        assertThat(view.byStatus().values()).containsOnly(0L);
        assertThat(view.unassigned()).isZero();
        assertThat(view.overdue()).isZero();
        verify(overduePolicy, times(0)).isOverdue(any(Task.class));
    }

    @Test
    void overdueCountFollowsThePolicyAnswerForEachTask() {
        Task late = newTask(TaskStatus.IN_PROGRESS, new Member(), Instant.EPOCH);
        Task fine = newTask(TaskStatus.TODO);
        when(overduePolicy.isOverdue(late)).thenReturn(true);
        when(overduePolicy.isOverdue(fine)).thenReturn(false);

        TaskCountsView view = new TaskCountsCalculator(overduePolicy).calculate(List.of(late, fine));

        assertThat(view.overdue()).isEqualTo(1L);
        assertThat(view.unassigned()).isEqualTo(1L);
        assertThat(view.byStatus().get(TaskStatus.IN_PROGRESS)).isEqualTo(1L);
        assertThat(view.byStatus().get(TaskStatus.TODO)).isEqualTo(1L);
        assertThat(view.byStatus().get(TaskStatus.DONE)).isZero();
    }
}
