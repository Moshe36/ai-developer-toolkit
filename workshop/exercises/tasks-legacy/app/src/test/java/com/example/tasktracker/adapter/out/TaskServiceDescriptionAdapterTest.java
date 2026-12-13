package com.example.tasktracker.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

class TaskServiceDescriptionAdapterTest {

    private final TaskService taskService = mock(TaskService.class);
    private final TaskServiceDescriptionAdapter adapter = new TaskServiceDescriptionAdapter(taskService);

    @Test
    void forwardsToTaskService() {
        TaskView expected = new TaskView(5L, "t", "d", null, null, null);
        when(taskService.changeDescription(5L, "d")).thenReturn(expected);

        assertThat(adapter.changeDescription(5L, "d")).isSameAs(expected);
        verify(taskService).changeDescription(5L, "d");
    }
}
