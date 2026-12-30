package com.example.tasktracker.rules;

import java.time.Instant;

public interface TaskDueDateRule {

    void check(Instant dueDate);
}
