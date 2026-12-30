package com.example.tasktracker.processing;

import java.util.EnumMap;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.web.dto.TaskCountsView;

@ExtendWith(MockitoExtension.class)
abstract class AbstractTaskCountsProcessorMockitoTest {

    protected TaskCountsView viewOf(long todo, long inProgress, long done, long unassigned, long overdue) {
        EnumMap<TaskStatus, Long> counts = new EnumMap<>(TaskStatus.class);
        counts.put(TaskStatus.TODO, todo);
        counts.put(TaskStatus.IN_PROGRESS, inProgress);
        counts.put(TaskStatus.DONE, done);
        return new TaskCountsView(counts, unassigned, overdue);
    }
}
