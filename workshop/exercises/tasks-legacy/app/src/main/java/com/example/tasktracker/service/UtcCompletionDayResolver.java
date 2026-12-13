package com.example.tasktracker.service;

import java.time.LocalDate;
import java.time.ZoneOffset;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Task;

@Component
public class UtcCompletionDayResolver implements CompletionDayResolver {

    @Override
    public LocalDate resolve(Task task) {
        if (task.getCompletedAt() == null) {
            return null;
        }
        return task.getCompletedAt().atOffset(ZoneOffset.UTC).toLocalDate();
    }
}
