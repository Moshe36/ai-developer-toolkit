package com.example.tasktracker.rules;

import com.example.tasktracker.service.TaskFilter;

public interface TaskFilterRule {

    void check(TaskFilter filter);
}
