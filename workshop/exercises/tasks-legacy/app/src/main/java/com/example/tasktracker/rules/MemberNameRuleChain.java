package com.example.tasktracker.rules;

import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class MemberNameRuleChain {

    private final List<MemberNameRule> rules;

    public MemberNameRuleChain(List<MemberNameRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public String check(String name) {
        rules.forEach(rule -> rule.check(name));
        return name;
    }
}