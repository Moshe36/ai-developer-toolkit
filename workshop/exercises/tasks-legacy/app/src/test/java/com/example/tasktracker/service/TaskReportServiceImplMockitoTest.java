package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.data.domain.Sort;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.web.dto.TaskCountsView;

class TaskReportServiceImplMockitoTest extends AbstractTaskReportMockitoTest {

    private static final Sort BY_ID = Sort.by("id");

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private MemberService memberService;
    @Mock
    private TaskCountsCalculator calculator;

    private TaskReportServiceImpl service() {
        return new TaskReportServiceImpl(taskRepository, memberService, calculator);
    }

    private TaskCountsView emptyView() {
        return new TaskCountsView(Map.of(TaskStatus.TODO, 0L), 0, 0);
    }

    @Test
    void withoutAssigneeAllTasksAreCountedAndMembersAreNotChecked() {
        List<Task> tasks = List.of(newTask(TaskStatus.TODO));
        TaskCountsView expected = emptyView();
        when(taskRepository.findAll(BY_ID)).thenReturn(tasks);
        when(calculator.calculate(tasks)).thenReturn(expected);

        assertThat(service().taskCounts(new TaskCountsQuery(null))).isSameAs(expected);

        verifyNoInteractions(memberService);
        verify(taskRepository, never()).findByAssigneeId(anyLong(), any(Sort.class));
    }

    @Test
    void withAssigneeTheMemberIsCheckedAndOnlyTheirTasksAreCounted() {
        List<Task> tasks = List.of(newTask(TaskStatus.DONE));
        TaskCountsView expected = emptyView();
        when(taskRepository.findByAssigneeId(7L, BY_ID)).thenReturn(tasks);
        when(calculator.calculate(tasks)).thenReturn(expected);

        assertThat(service().taskCounts(new TaskCountsQuery(7L))).isSameAs(expected);

        verify(memberService).requireMember(7L, Constants.Fields.ASSIGNEE_ID);
        verify(taskRepository, never()).findAll(any(Sort.class));
    }

    @Test
    void unknownMemberFailsBeforeAnyTaskIsLoaded() {
        IllegalStateException failure = new IllegalStateException("no such member");
        when(memberService.requireMember(eq(999L), eq(Constants.Fields.ASSIGNEE_ID))).thenThrow(failure);

        assertThatThrownBy(() -> service().taskCounts(new TaskCountsQuery(999L))).isSameAs(failure);

        verifyNoInteractions(taskRepository, calculator);
    }
}
