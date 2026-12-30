package com.example.library.condition;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.CopyCondition;
import com.example.library.exception.InvalidFieldException;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * V2 path, selected with {@code library.condition.v2-enabled=true}: looks the name up in the
 * {@link ConditionStrategyRegistry}. Gives the same answers as {@link ConditionResolver}.
 */
@Component
@ConditionalOnProperty(name = ConditionConstants.V2_ENABLED_PROPERTY, havingValue = "true")
public class ConditionResolverV2 implements ConditionResolving {

    private final ConditionStrategyRegistry registry;

    public ConditionResolverV2(ConditionStrategyRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean accepts(String name) {
        return name == null || registry.find(name).isPresent();
    }

    @Override
    public CopyCondition resolve(String name) {
        if (name == null) {
            return ConditionConstants.DEFAULT_CONDITION;
        }
        return registry.find(name).map(ConditionStrategy::condition).orElseThrow(
                () -> new InvalidFieldException(ConditionConstants.FIELD, ConditionConstants.INVALID_CONDITION_MESSAGE));
    }
}
