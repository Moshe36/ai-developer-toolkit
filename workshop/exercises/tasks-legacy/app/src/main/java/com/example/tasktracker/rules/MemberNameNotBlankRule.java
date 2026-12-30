package com.example.tasktracker.rules;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.ValidationFailedException;

@Component
public class MemberNameNotBlankRule implements MemberNameRule {

    @Override
    public void check(String name) {
        if (name == null || name.isBlank()) {
            throw new ValidationFailedException("Field 'name' must not be blank.", Constants.Fields.NAME);
        }
    }
}