package com.example.library.condition;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.CopyCondition;
import com.example.library.exception.InvalidFieldException;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Turns the condition text of a return request into a {@link CopyCondition}: a missing value is the default
 * ({@code GOOD}), anything that is not exactly a known name is refused with {@code 400 VALIDATION_FAILED} on
 * {@code condition}.
 */
@Component
@ConditionalOnProperty(name = ConditionConstants.V2_ENABLED_PROPERTY, havingValue = "false", matchIfMissing = true)
public class ConditionResolver implements ConditionResolving {

    private final Map<String, CopyCondition> byName = Arrays.stream(CopyCondition.values())
            .collect(Collectors.toUnmodifiableMap(CopyCondition::name, Function.identity()));

    @Override
    public boolean accepts(String name) {
        return name == null || byName.containsKey(name);
    }

    @Override
    public CopyCondition resolve(String name) {
        if (name == null) {
            return ConditionConstants.DEFAULT_CONDITION;
        }
        CopyCondition found = byName.get(name);
        if (found == null) {
            throw new InvalidFieldException(ConditionConstants.FIELD, ConditionConstants.INVALID_CONDITION_MESSAGE);
        }
        return found;
    }
}