package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.service.TaskPriorityCommand;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskPriorityChangeProcessorTest {

    @Mock
    private TaskService taskService;

    @InjectMocks
    private TaskPriorityChangeProcessor processor;

    @Test
    void delegatesCommandToTaskService() {
        TaskView expected = new TaskView(1L, "t", null, null, null);
        when(taskService.changePriority(1L, TaskPriority.LOW)).thenReturn(expected);

        assertThat(processor.process(new TaskPriorityCommand(1L, TaskPriority.LOW))).isSameAs(expected);
        verify(taskService).changePriority(1L, TaskPriority.LOW);
    }
}
