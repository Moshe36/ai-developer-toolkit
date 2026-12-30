package com.example.tasktracker.rules;

import com.example.tasktracker.service.CompletedTasksQuery;

public interface CompletedTasksRule {

    void check(CompletedTasksQuery query);
}
