package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.service.TaskCreateCommand;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskCreateProcessorTest {

    @Mock
    private TaskService taskService;

    @InjectMocks
    private TaskCreateProcessor processor;

    @Test
    void delegatesCommandToTaskService() {
        TaskView expected = new TaskView(1L, "t", "d", null, null, null);
        when(taskService.create("t", "d", null, null)).thenReturn(expected);

        assertThat(processor.process(new TaskCreateCommand("t", "d"))).isSameAs(expected);
        verify(taskService).create("t", "d", null, null);
    }
}