package com.example.library.mapper;

import com.example.library.condition.ConditionResolving;
import com.example.library.constants.ConditionConstants;
import com.example.library.dto.ReturnRequest;
import com.example.library.lending.ReturnCommand;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = ConditionConstants.MAPPER_V2_ENABLED_PROPERTY, havingValue = "false", matchIfMissing = true)
public class ReturnMapper implements ReturnCommandMapping {

    private final ConditionResolving conditionResolver;

    public ReturnMapper(ConditionResolving conditionResolver) {
        this.conditionResolver = conditionResolver;
    }

    @Override
    /** The request body is optional; without one (or without a condition) the return is {@code GOOD}. */
    public ReturnCommand toCommand(Long copyId, ReturnRequest request) {
        return new ReturnCommand(copyId, conditionResolver.resolve(request == null ? null : request.condition()));
    }
}