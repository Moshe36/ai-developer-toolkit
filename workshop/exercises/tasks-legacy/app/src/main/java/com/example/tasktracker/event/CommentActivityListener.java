package com.example.tasktracker.event;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
public class CommentActivityListener {

    private final CommentActivityRecorder recorder;

    public CommentActivityListener(CommentActivityRecorder recorder) {
        this.recorder = recorder;
    }

    @Order(10)
    @EventListener
    public void onCommentAdded(CommentAddedEvent event) {
        recorder.record(event);
    }
}
