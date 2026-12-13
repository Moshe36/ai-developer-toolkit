package com.example.tasktracker.service;

import java.time.ZoneOffset;

import org.springframework.stereotype.Component;

@Component
public class CompletedTasksWindowFactory {

    public CompletedTasksWindow create(CompletedTasksQuery query) {
        return new CompletedTasksWindowBuilder()
                .from(query.start().atStartOfDay().toInstant(ZoneOffset.UTC))
                .to(query.end().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC))
                .build();
    }
}
