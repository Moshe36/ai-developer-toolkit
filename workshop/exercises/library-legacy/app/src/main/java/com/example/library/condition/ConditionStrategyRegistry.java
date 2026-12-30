package com.example.library.condition;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

@Component
public class ConditionStrategyRegistry {

    private final List<ConditionStrategy> strategies;

    public ConditionStrategyRegistry(ConditionStrategyFactory factory) {
        this.strategies = factory.createAll();
    }

    public Optional<ConditionStrategy> find(String name) {
        return strategies.stream().filter(strategy -> strategy.matches(name)).findFirst();
    }
}
