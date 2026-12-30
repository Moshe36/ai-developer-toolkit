package com.example.tasktracker.rules;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.TaskFilter;

@Component
public class TaskFilterRuleChain {

    private final List<TaskFilterRule> rules;

    public TaskFilterRuleChain(List<TaskFilterRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public TaskFilter check(TaskFilter filter) {
        rules.forEach(rule -> rule.check(filter));
        return filter;
    }
}
