package com.example.tasktracker.rules;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class TaskDueDateRuleChain {

    private final List<TaskDueDateRule> rules;

    public TaskDueDateRuleChain(List<TaskDueDateRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public Instant check(Instant dueDate) {
        rules.forEach(rule -> rule.check(dueDate));
        return dueDate;
    }
}
