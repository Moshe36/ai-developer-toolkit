package com.example.tasktracker.rules;

import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class MemberWipLimitRuleChain {

    private final List<MemberWipLimitRule> rules;

    public MemberWipLimitRuleChain(List<MemberWipLimitRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public int check(int wipLimit) {
        rules.forEach(rule -> rule.check(wipLimit));
        return wipLimit;
    }
}