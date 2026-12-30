package com.example.tasktracker.service;

import java.time.temporal.ChronoUnit;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.InvalidParameterException;

public final class CompletedTasksRangeValidator {

    private CompletedTasksRangeValidator() {
    }

    public static CompletedTasksQuery validate(CompletedTasksQuery query, int maxRangeDays) {
        if (query.end().isBefore(query.start())) {
            throw new InvalidParameterException(Constants.Messages.END_BEFORE_START, Constants.Fields.END);
        }
        if (ChronoUnit.DAYS.between(query.start(), query.end()) + 1 > maxRangeDays) {
            throw new InvalidParameterException(String.format(Constants.Messages.RANGE_TOO_LONG, maxRangeDays),
                    Constants.Fields.END);
        }
        return query;
    }
}
