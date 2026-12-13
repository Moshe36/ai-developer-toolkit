package com.example.tasktracker.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;

@Component
public class TaskReopenedLogger extends AbstractTaskEventLogger {

    @EventListener
    public void onReopened(TaskReopenedEvent event) {
        logTaskEvent(Constants.LogMessages.TASK_REOPENED, event.taskId());
    }
}
