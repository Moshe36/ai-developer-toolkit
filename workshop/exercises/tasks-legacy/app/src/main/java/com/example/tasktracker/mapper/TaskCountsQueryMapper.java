package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.TaskCountsQuery;

@Component
public class TaskCountsQueryMapper {

    public TaskCountsQuery toQuery(Long assigneeId) {
        return new TaskCountsQuery(assigneeId);
    }
}
