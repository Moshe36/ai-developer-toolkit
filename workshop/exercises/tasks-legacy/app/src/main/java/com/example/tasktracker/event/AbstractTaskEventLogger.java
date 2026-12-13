package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class AbstractTaskEventLogger {

    private final Logger log = LoggerFactory.getLogger(getClass());

    protected void logTaskEvent(String message, Long taskId) {
        log.info(message, taskId);
    }
}
