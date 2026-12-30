package com.example.tasktracker.rules;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;

@Component
public class OverduePolicyFactory {

    private final OverduePolicyRegistry registry;

    public OverduePolicyFactory(OverduePolicyRegistry registry) {
        this.registry = registry;
    }

    public String activePolicyName() {
        return Constants.BeanNames.OVERDUE_POLICY;
    }

    public OverduePolicy activePolicy() {
        return registry.lookup(activePolicyName());
    }
}
