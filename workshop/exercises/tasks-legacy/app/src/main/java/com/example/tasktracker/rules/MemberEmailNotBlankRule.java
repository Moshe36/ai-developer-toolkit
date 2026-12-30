package com.example.tasktracker.rules;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.ValidationFailedException;

@Component
public class MemberEmailNotBlankRule implements MemberEmailRule {

    @Override
    public void check(String email) {
        if (email == null || email.isBlank()) {
            throw new ValidationFailedException("Field 'email' must not be blank.", Constants.Fields.EMAIL);
        }
    }
}
