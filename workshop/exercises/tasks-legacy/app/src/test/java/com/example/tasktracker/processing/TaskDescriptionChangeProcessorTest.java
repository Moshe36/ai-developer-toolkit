package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.service.TaskDescriptionCommand;
import com.example.tasktracker.port.out.TaskDescriptionPort;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskDescriptionChangeProcessorTest {

    @Mock
    private TaskDescriptionPort taskService;

    @InjectMocks
    private TaskDescriptionChangeProcessor processor;

    @Test
    void delegatesCommandToTaskService() {
        TaskView expected = new TaskView(1L, "t", "d", null, null, null);
        when(taskService.changeDescription(1L, "d")).thenReturn(expected);

        assertThat(processor.process(new TaskDescriptionCommand(1L, "d"))).isSameAs(expected);
        verify(taskService).changeDescription(1L, "d");
    }
}