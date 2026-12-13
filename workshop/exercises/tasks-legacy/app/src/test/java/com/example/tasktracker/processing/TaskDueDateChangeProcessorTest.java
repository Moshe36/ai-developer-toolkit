package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.mapper.TaskDueDateCommandMapper;
import com.example.tasktracker.service.TaskDueDateCommand;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.web.dto.ChangeDueDateRequest;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskDueDateChangeProcessorTest {

    @Mock
    private TaskService taskService;

    @InjectMocks
    private TaskDueDateChangeProcessor processor;

    @Test
    void delegatesToChangeDueDate() {
        Instant due = Instant.parse("2026-12-31T17:00:00Z");
        TaskView expected = new TaskView(1L, "t", null, null, null);
        when(taskService.changeDueDate(1L, due)).thenReturn(expected);

        assertThat(processor.process(new TaskDueDateCommand(1L, due))).isSameAs(expected);
        verify(taskService).changeDueDate(1L, due);
    }

    @Test
    void mapperBuildsSetAndRemovalCommands() {
        Instant due = Instant.parse("2026-12-31T17:00:00Z");
        TaskDueDateCommandMapper mapper = new TaskDueDateCommandMapper();
        assertThat(mapper.toCommand(4L, new ChangeDueDateRequest(due))).isEqualTo(new TaskDueDateCommand(4L, due));
        assertThat(mapper.toRemovalCommand(4L)).isEqualTo(new TaskDueDateCommand(4L, null));
    }
}
