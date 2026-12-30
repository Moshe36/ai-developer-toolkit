package com.example.tasktracker.aspect;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.service.CommentValidator;

@Aspect
@Component
@Order(50)
public class CommentInputValidationAspect {

    private final CommentValidator validator;

    public CommentInputValidationAspect(CommentValidator validator) {
        this.validator = validator;
    }

    @Before("@annotation(com.example.tasktracker.aspect.ValidatedCommentInput)")
    public void validate(JoinPoint joinPoint) {
        for (Object argument : joinPoint.getArgs()) {
            if (argument instanceof CommentCreateCommand command) {
                validator.validateAuthorId(command.authorId());
                validator.validateText(command.text());
            }
        }
    }
}
