package com.example.tasktracker.event;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "tasktracker.comments", name = "activity-recording", havingValue = "false")
public class NoOpCommentActivityRecorder implements CommentActivityRecorder {

    @Override
    public void record(CommentAddedEvent event) {
        // recording switched off by tasktracker.comments.activity-recording=false
    }
}
