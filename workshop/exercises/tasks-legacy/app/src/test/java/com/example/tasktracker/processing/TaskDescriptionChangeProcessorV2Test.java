package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.config.LimitProperties;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.rules.DescriptionMaxLengthRule;
import com.example.tasktracker.rules.TaskDescriptionRuleChain;
import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.port.out.TaskDescriptionPort;
import com.example.tasktracker.web.dto.TaskView;

class TaskDescriptionChangeProcessorV2Test {

    private final TaskDescriptionPort taskService = mock(TaskDescriptionPort.class);
    private final TaskDescriptionChangeProcessorV2 processor = new TaskDescriptionChangeProcessorV2(
            new TaskDescriptionRuleChain(List.of(new DescriptionMaxLengthRule(new LimitProperties(null)))), taskService);

    @Test
    void delegatesValidCommand() {
        TaskView expected = new TaskView(3L, "t", "d", null, null, null);
        when(taskService.changeDescription(3L, "d")).thenReturn(expected);
        assertThat(processor.process(new TaskDescriptionCommand(3L, "d"))).isSameAs(expected);
        verify(taskService).changeDescription(3L, "d");
    }

    @Test
    void rejectsTooLongDescriptionWithoutCallingService() {
        assertThatThrownBy(() -> processor.process(new TaskDescriptionCommand(3L, "x".repeat(2001))))
                .isInstanceOf(ValidationFailedException.class);
        verifyNoInteractions(taskService);
    }
}