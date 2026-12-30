package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.service.TaskFilter;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskSearchProcessorTest {

    @Mock
    private TaskService taskService;

    @InjectMocks
    private TaskSearchProcessor processor;

    @Test
    void delegatesFilterToTaskService() {
        TaskFilter filter = TaskFilter.builder().assigneeId(1L).status(TaskStatus.DONE).build();
        List<TaskView> expected = List.of();
        when(taskService.search(filter)).thenReturn(expected);

        assertThat(processor.process(filter)).isSameAs(expected);
        verify(taskService).search(filter);
    }

    @Test
    void rejectsUnassignedCombinedWithAssigneeWithoutCallingService() {
        TaskFilter filter = TaskFilter.builder().assigneeId(1L).unassigned(true).build();

        assertThatThrownBy(() -> processor.process(filter)).isInstanceOf(InvalidParameterException.class);
        verifyNoInteractions(taskService);
    }}
