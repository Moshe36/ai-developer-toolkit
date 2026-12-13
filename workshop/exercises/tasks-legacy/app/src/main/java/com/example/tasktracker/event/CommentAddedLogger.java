package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class CommentAddedLogger {

    private static final Logger LOG = LoggerFactory.getLogger(CommentAddedLogger.class);

    @EventListener
    public void onCommentAdded(CommentAddedEvent event) {
        LOG.info("Comment {} added to task {} by member {}", event.commentId(), event.taskId(), event.authorId());
    }
}
