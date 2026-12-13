package com.example.library.condition;

import java.util.Arrays;
import java.util.List;

import com.example.library.domain.CopyCondition;

import org.springframework.stereotype.Component;

/** Makes one strategy for every {@link CopyCondition}. */
@Component
public class ConditionStrategyFactory {

    public ConditionStrategy create(CopyCondition condition) {
        return new NamedConditionStrategy(condition);
    }

    public List<ConditionStrategy> createAll() {
        return Arrays.stream(CopyCondition.values()).map(this::create).toList();
    }
}
