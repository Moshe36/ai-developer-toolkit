package com.example.tasktracker.event;

import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.domain.TaskStatus;

public final class TaskEventPublishingHelper {

    private TaskEventPublishingHelper() {
    }

    public static void publishReopened(ApplicationEventPublisher events, Long taskId, TaskStatus previous,
            TaskStatus target) {
        events.publishEvent(new TaskStatusChangedEvent(taskId, previous, target));
        events.publishEvent(new TaskReopenedEvent(taskId));
    }
}
