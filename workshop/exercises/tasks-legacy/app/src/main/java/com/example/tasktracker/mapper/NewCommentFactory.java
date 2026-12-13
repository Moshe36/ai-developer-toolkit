package com.example.tasktracker.mapper;

import java.time.Clock;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.NewComment;
import com.example.tasktracker.service.CommentCreateCommand;

@Component
public class NewCommentFactory {

    private final Clock clock;

    public NewCommentFactory(Clock clock) {
        this.clock = clock;
    }

    public NewComment fromCommand(CommentCreateCommand command) {
        return NewComment.builder().taskId(command.taskId()).authorId(command.authorId()).text(command.text())
                .createdAt(clock.instant().truncatedTo(ChronoUnit.MILLIS)).build();
    }
}
