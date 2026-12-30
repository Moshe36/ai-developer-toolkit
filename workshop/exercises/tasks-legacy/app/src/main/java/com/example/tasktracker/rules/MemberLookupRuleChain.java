package com.example.tasktracker.rules;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.MemberLookupQuery;

@Component
public class MemberLookupRuleChain {

    private final List<MemberLookupRule> rules;

    public MemberLookupRuleChain(List<MemberLookupRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public MemberLookupQuery check(MemberLookupQuery query) {
        rules.forEach(rule -> rule.check(query));
        return query;
    }
}
