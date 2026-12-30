package com.example.tasktracker.rules;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.service.TaskFilter;

@Component
public class UnassignedExcludesAssigneeRule implements TaskFilterRule {

    @Override
    public void check(TaskFilter filter) {
        if (filter.unassigned() && filter.assigneeId() != null) {
            throw new InvalidParameterException("Parameter 'unassigned' must not be combined with 'assigneeId'.",
                    Constants.Fields.UNASSIGNED);
        }
    }
}
