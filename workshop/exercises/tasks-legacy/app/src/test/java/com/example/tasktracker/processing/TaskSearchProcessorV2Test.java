package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.event.TaskSearchedEvent;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.rules.TaskFilterRuleChain;
import com.example.tasktracker.rules.UnassignedExcludesAssigneeRule;
import com.example.tasktracker.service.TaskFilter;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskSearchProcessorV2Test {

    @Mock
    private TaskService taskService;
    @Mock
    private ApplicationEventPublisher events;

    private TaskSearchProcessorV2 processor() {
        return new TaskSearchProcessorV2(new TaskFilterRuleChain(List.of(new UnassignedExcludesAssigneeRule())),
                taskService, events);
    }

    @Test
    void passesValidFilterToService() {
        TaskFilter filter = TaskFilter.builder().unassigned(true).build();
        List<TaskView> expected = List.of();
        when(taskService.search(filter)).thenReturn(expected);

        assertThat(processor().process(filter)).isSameAs(expected);
        verify(taskService).search(filter);
        verify(events).publishEvent(new TaskSearchedEvent(filter, 0));
    }

    @Test
    void rejectsUnassignedWithAssignee() {
        TaskFilter filter = TaskFilter.builder().unassigned(true).assigneeId(2L).build();

        assertThatThrownBy(() -> processor().process(filter))
                .isInstanceOf(InvalidParameterException.class)
                .hasFieldOrPropertyWithValue("field", "unassigned");
        verifyNoInteractions(taskService, events);
    }
}
