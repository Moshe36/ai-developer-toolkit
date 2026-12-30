package com.example.tasktracker.rules;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.common.FieldValidationUtils;
import com.example.tasktracker.config.CommentProperties;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.service.CommentCreateCommand;

@Order(2)
@Component
public class CommentTextRule implements CommentRule {

    private final int maxLength;

    public CommentTextRule(CommentProperties properties) {
        this.maxLength = properties.maxTextLength();
    }

    @Override
    public void check(CommentCreateCommand command) {
        FieldValidationUtils.requireNotBlank(command.text(), Constants.Fields.TEXT);
        if (command.text().length() > maxLength) {
            throw new ValidationFailedException("Field 'text' must be at most " + maxLength + " characters.",
                    Constants.Fields.TEXT);
        }
    }
}
