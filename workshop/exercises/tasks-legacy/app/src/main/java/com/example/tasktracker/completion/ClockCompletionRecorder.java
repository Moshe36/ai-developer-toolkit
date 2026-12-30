package com.example.tasktracker.completion;

import java.time.Clock;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

@Component
public class ClockCompletionRecorder implements CompletionRecorder {

    private final Clock clock;

    public ClockCompletionRecorder(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean record(Task task, TaskStatus target) {
        if (target != TaskStatus.DONE || task.getCompletedAt() != null) {
            return false;
        }
        task.setCompletedAt(clock.instant().truncatedTo(ChronoUnit.MILLIS));
        return true;
    }

    @Override
    public boolean clear(Task task) {
        if (task.getCompletedAt() == null) {
            return false;
        }
        task.setCompletedAt(null);
        return true;
    }
}
