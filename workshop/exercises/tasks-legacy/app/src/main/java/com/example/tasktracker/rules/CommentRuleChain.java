package com.example.tasktracker.rules;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.CommentCreateCommand;

@Component
public class CommentRuleChain {

    private final List<CommentRule> rules;

    public CommentRuleChain(List<CommentRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public CommentCreateCommand check(CommentCreateCommand command) {
        rules.forEach(rule -> rule.check(command));
        return command;
    }
}
