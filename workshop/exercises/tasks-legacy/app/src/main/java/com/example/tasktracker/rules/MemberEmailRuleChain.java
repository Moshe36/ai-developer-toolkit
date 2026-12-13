package com.example.tasktracker.rules;

import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class MemberEmailRuleChain {

    private final List<MemberEmailRule> rules;

    public MemberEmailRuleChain(List<MemberEmailRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public String check(String email) {
        rules.forEach(rule -> rule.check(email));
        return email;
    }
}
