package com.example.tasktracker.rules;

import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class TaskDescriptionRuleChain {

    private final List<TaskDescriptionRule> rules;

    public TaskDescriptionRuleChain(List<TaskDescriptionRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public String check(String description) {
        rules.forEach(rule -> rule.check(description));
        return description;
    }
}