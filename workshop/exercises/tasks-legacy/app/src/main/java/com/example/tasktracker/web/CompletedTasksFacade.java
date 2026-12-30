package com.example.tasktracker.web;

import org.springframework.stereotype.Component;

import com.example.tasktracker.mapper.CompletedTasksQueryMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.CompletedTasksQuery;
import com.example.tasktracker.web.dto.CompletedTasksView;

@Component
public class CompletedTasksFacade {

    private final Processor<CompletedTasksQuery, CompletedTasksView> completedTasksProcessor;
    private final CompletedTasksQueryMapper completedTasksQueryMapper;

    public CompletedTasksFacade(Processor<CompletedTasksQuery, CompletedTasksView> completedTasksProcessor,
            CompletedTasksQueryMapper completedTasksQueryMapper) {
        this.completedTasksProcessor = completedTasksProcessor;
        this.completedTasksQueryMapper = completedTasksQueryMapper;
    }

    public CompletedTasksView completedTasks(String start, String end, Long assigneeId) {
        return completedTasksProcessor.process(completedTasksQueryMapper.toQuery(start, end, assigneeId));
    }
}
