package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.example.tasktracker.repository.CommentRepository;

@Component
@ConditionalOnProperty(prefix = "tasktracker.comments", name = "activity-recording", havingValue = "true", matchIfMissing = true)
public class LoggingCommentActivityRecorder implements CommentActivityRecorder {

    private static final Logger LOG = LoggerFactory.getLogger(LoggingCommentActivityRecorder.class);

    private final CommentRepository commentRepository;

    public LoggingCommentActivityRecorder(CommentRepository commentRepository) {
        this.commentRepository = commentRepository;
    }

    @Override
    public void record(CommentAddedEvent event) {
        LOG.debug("Task {} now has {} comments", event.taskId(),
                commentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(event.taskId()).size());
    }
}
