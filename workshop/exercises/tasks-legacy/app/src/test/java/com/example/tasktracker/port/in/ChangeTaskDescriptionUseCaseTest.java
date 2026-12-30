package com.example.tasktracker.port.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.web.dto.TaskView;

class ChangeTaskDescriptionUseCaseTest {

    @SuppressWarnings("unchecked")
    private final Processor<TaskDescriptionCommand, TaskView> processor = mock(Processor.class);

    @Test
    void delegatesToProcessor() {
        TaskView expected = new TaskView(2L, "t", "d", null, null, null);
        TaskDescriptionCommand command = new TaskDescriptionCommand(2L, "d");
        when(processor.process(command)).thenReturn(expected);

        assertThat(new ProcessorBackedChangeTaskDescriptionUseCase(processor).changeDescription(command))
                .isSameAs(expected);
        verify(processor).process(command);
    }
}
