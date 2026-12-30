package com.example.tasktracker.rules;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.CompletedTasksQuery;

@Component
public class CompletedTasksRuleChain {

    private final List<CompletedTasksRule> rules;

    public CompletedTasksRuleChain(List<CompletedTasksRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public CompletedTasksQuery check(CompletedTasksQuery query) {
        rules.forEach(rule -> rule.check(query));
        return query;
    }
}
