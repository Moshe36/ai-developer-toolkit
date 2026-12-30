package com.example.tasktracker.rules;

import java.time.temporal.ChronoUnit;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.ReportProperties;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.service.CompletedTasksQuery;

@Component
@Order(20)
public class CompletedTasksRangeLengthRule implements CompletedTasksRule {

    private final ReportProperties properties;

    public CompletedTasksRangeLengthRule(ReportProperties properties) {
        this.properties = properties;
    }

    @Override
    public void check(CompletedTasksQuery query) {
        long days = ChronoUnit.DAYS.between(query.start(), query.end()) + 1;
        if (days > properties.maxRangeDays()) {
            throw new InvalidParameterException(
                    String.format(Constants.Messages.RANGE_TOO_LONG, properties.maxRangeDays()),
                    Constants.Fields.END);
        }
    }
}
