package com.example.tasktracker.adapter.out;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.example.tasktracker.event.CommentAddedEvent;
import com.example.tasktracker.event.CommentsListedEvent;
import com.example.tasktracker.port.out.CommentEventPort;

@Component
public class SpringCommentEventAdapter implements CommentEventPort {

    private final ApplicationEventPublisher events;

    public SpringCommentEventAdapter(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    public void commentAdded(Long commentId, Long taskId, Long authorId) {
        events.publishEvent(new CommentAddedEvent(commentId, taskId, authorId));
    }

    @Override
    public void commentsListed(Long taskId, int count) {
        events.publishEvent(new CommentsListedEvent(taskId, count));
    }
}
