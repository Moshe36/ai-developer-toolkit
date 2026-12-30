package com.example.tasktracker.rules;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.service.CommentCreateCommand;

@Order(1)
@Component
public class CommentAuthorRequiredRule implements CommentRule {

    @Override
    public void check(CommentCreateCommand command) {
        if (command.authorId() == null) {
            throw new ValidationFailedException("Field 'authorId' must not be null.", Constants.Fields.AUTHOR_ID);
        }
    }
}
