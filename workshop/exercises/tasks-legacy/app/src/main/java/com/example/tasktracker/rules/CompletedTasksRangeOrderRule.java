package com.example.tasktracker.rules;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.service.CompletedTasksQuery;

@Component
@Order(10)
public class CompletedTasksRangeOrderRule implements CompletedTasksRule {

    @Override
    public void check(CompletedTasksQuery query) {
        if (query.end().isBefore(query.start())) {
            throw new InvalidParameterException(Constants.Messages.END_BEFORE_START, Constants.Fields.END);
        }
    }
}
