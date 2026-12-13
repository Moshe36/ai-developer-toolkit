package com.example.tasktracker.mapper;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.service.CompletedTasksQuery;

@Component
public class CompletedTasksQueryMapper {

    public CompletedTasksQuery toQuery(String start, String end, Long assigneeId) {
        LocalDate startDate = parseDate(start, Constants.Fields.START);
        LocalDate endDate = parseDate(end, Constants.Fields.END);
        return new CompletedTasksQuery(startDate, endDate, assigneeId);
    }

    private LocalDate parseDate(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidParameterException(String.format(Constants.Messages.DATE_REQUIRED, field), field);
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidParameterException(String.format(Constants.Messages.DATE_MALFORMED, field), field);
        }
    }
}
