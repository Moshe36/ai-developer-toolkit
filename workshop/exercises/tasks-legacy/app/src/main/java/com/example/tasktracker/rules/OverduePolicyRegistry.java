package com.example.tasktracker.rules;

import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

@Component
public class OverduePolicyRegistry {

    private final ApplicationContext context;

    public OverduePolicyRegistry(ApplicationContext context) {
        this.context = context;
    }

    public OverduePolicy lookup(String beanName) {
        return context.getBean(beanName, OverduePolicy.class);
    }
}
