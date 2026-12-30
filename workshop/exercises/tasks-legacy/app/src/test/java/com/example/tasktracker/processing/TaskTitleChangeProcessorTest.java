package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.service.TaskTitleCommand;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskTitleChangeProcessorTest {

    @Mock
    private TaskService taskService;

    @InjectMocks
    private TaskTitleChangeProcessor processor;

    @Test
    void delegatesCommandToTaskService() {
        TaskView expected = new TaskView(1L, "new", null, null, null);
        when(taskService.changeTitle(1L, "new")).thenReturn(expected);

        assertThat(processor.process(new TaskTitleCommand(1L, "new"))).isSameAs(expected);
        verify(taskService).changeTitle(1L, "new");
    }
}
