package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.ReportProperties;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.web.dto.CompletedTasksView;

class CompletedTasksReportServiceImplMockitoTest extends AbstractTaskReportMockitoTest {

    private static final Instant FROM = Instant.parse("2026-03-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-03-04T00:00:00Z");

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private MemberService memberService;
    @Mock
    private CompletedTasksCalculator calculator;

    private CompletedTasksReportServiceImpl service() {
        return new CompletedTasksReportServiceImpl(taskRepository, memberService, calculator,
                new ReportProperties(90), new CompletedTasksWindowFactory());
    }

    private CompletedTasksQuery query(String start, String end, Long assigneeId) {
        return new CompletedTasksQuery(LocalDate.parse(start), LocalDate.parse(end), assigneeId);
    }

    @Test
    void withoutMemberAllCompletedTasksOfTheInclusiveUtcRangeAreLoaded() {
        CompletedTasksQuery query = query("2026-03-01", "2026-03-03", null);
        List<Task> tasks = List.of(newTask(TaskStatus.DONE));
        CompletedTasksView expected = new CompletedTasksView(query.start(), query.end(), 0, List.of());
        when(taskRepository.findCompletedBetween(TaskStatus.DONE, FROM, TO)).thenReturn(tasks);
        when(calculator.calculate(query, tasks)).thenReturn(expected);

        assertThat(service().completedTasks(query)).isSameAs(expected);

        verifyNoInteractions(memberService);
    }

    @Test
    void withMemberTheMemberIsCheckedAndOnlyTheirTasksAreLoaded() {
        CompletedTasksQuery query = query("2026-03-01", "2026-03-03", 7L);
        List<Task> tasks = List.of(newTask(TaskStatus.DONE));
        CompletedTasksView expected = new CompletedTasksView(query.start(), query.end(), 0, List.of());
        when(taskRepository.findByStatusAndAssigneeIdAndCompletedAtGreaterThanEqualAndCompletedAtLessThan(
                TaskStatus.DONE, 7L, FROM, TO)).thenReturn(tasks);
        when(calculator.calculate(query, tasks)).thenReturn(expected);

        assertThat(service().completedTasks(query)).isSameAs(expected);

        verify(memberService).requireMember(7L, Constants.Fields.ASSIGNEE_ID);
        verify(taskRepository, never()).findCompletedBetween(any(), any(), any());
    }

    @Test
    void invalidRangeFailsBeforeTheMemberOrTasksAreTouched() {
        assertThatThrownBy(() -> service().completedTasks(query("2026-03-02", "2026-03-01", 7L)))
                .isInstanceOf(InvalidParameterException.class);

        verifyNoInteractions(memberService, taskRepository, calculator);
    }

    @Test
    void unknownMemberFailsBeforeAnyTaskIsLoaded() {
        IllegalStateException failure = new IllegalStateException("no such member");
        when(memberService.requireMember(eq(999L), eq(Constants.Fields.ASSIGNEE_ID))).thenThrow(failure);

        assertThatThrownBy(() -> service().completedTasks(query("2026-03-01", "2026-03-03", 999L)))
                .isSameAs(failure);

        verifyNoInteractions(taskRepository, calculator);
    }
}
