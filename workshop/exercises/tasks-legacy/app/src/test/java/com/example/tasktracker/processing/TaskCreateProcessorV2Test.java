package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.example.tasktracker.config.LimitProperties;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.rules.DescriptionMaxLengthRule;
import com.example.tasktracker.rules.DueDateNotInPastRule;
import com.example.tasktracker.rules.TaskDueDateRuleChain;
import com.example.tasktracker.rules.TaskDescriptionRuleChain;
import com.example.tasktracker.service.TaskCreateCommand;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

class TaskCreateProcessorV2Test {

    private static final Instant NOW = Instant.parse("2026-12-03T08:51:59.450Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final TaskService taskService = mock(TaskService.class);
    private final TaskCreateProcessorV2 processor = new TaskCreateProcessorV2(
            new TaskDescriptionRuleChain(List.of(new DescriptionMaxLengthRule(new LimitProperties(null)))),
            new TaskDueDateRuleChain(List.of(new DueDateNotInPastRule(CLOCK))), taskService);

    @Test
    void delegatesValidCommand() {
        TaskView expected = new TaskView(1L, "t", "d", null, null, null);
        when(taskService.create("t", "d", null, null)).thenReturn(expected);
        assertThat(processor.process(new TaskCreateCommand("t", "d"))).isSameAs(expected);
        verify(taskService).create("t", "d", null, null);
    }

    @Test
    void rejectsTooLongDescriptionWithoutCallingService() {
        assertThatThrownBy(() -> processor.process(new TaskCreateCommand("t", "x".repeat(2001))))
                .isInstanceOf(ValidationFailedException.class);
        verifyNoInteractions(taskService);
    }

    @Test
    void passesDueDateThroughAndRejectsPastOneWithoutCallingService() {
        TaskView expected = new TaskView(1L, "t", null, null, null);
        Instant due = NOW.plusSeconds(60);
        when(taskService.create("t", null, due, null)).thenReturn(expected);
        assertThat(processor.process(new TaskCreateCommand("t", null, due))).isSameAs(expected);

        org.mockito.Mockito.clearInvocations(taskService);
        assertThatThrownBy(() -> processor.process(new TaskCreateCommand("t", null, NOW.minusMillis(1))))
                .isInstanceOf(ValidationFailedException.class);
        verifyNoInteractions(taskService);
    }
}
