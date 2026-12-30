package com.example.library.condition;

import com.example.library.domain.CopyCondition;

public abstract class AbstractConditionStrategy implements ConditionStrategy {

    private final CopyCondition condition;

    protected AbstractConditionStrategy(CopyCondition condition) {
        this.condition = condition;
    }

    @Override
    public CopyCondition condition() {
        return condition;
    }

    @Override
    public boolean matches(String name) {
        return condition.name().equals(name);
    }
}
