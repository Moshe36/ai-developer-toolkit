package com.example.library.mapper;

import java.util.HashMap;
import java.util.Map;

import com.example.library.condition.ConditionResolving;
import com.example.library.constants.ConditionConstants;
import com.example.library.domain.CopyCondition;
import com.example.library.dto.ReturnRequest;
import com.example.library.lending.ReturnCommand;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * V2 path, selected with {@code library.condition.mapper-v2-enabled=true}: collects the request values in a payload map
 * and builds the command with {@link ReturnCommandBuilder}. Gives the same command as {@link ReturnMapper}.
 */
@Component
@ConditionalOnProperty(name = ConditionConstants.MAPPER_V2_ENABLED_PROPERTY, havingValue = "true")
public class ReturnMapperV2 implements ReturnCommandMapping {

    static final String COPY_ID_KEY = "copyId";

    private final ConditionResolving conditionResolver;

    public ReturnMapperV2(ConditionResolving conditionResolver) {
        this.conditionResolver = conditionResolver;
    }

    @Override
    public ReturnCommand toCommand(Long copyId, ReturnRequest request) {
        Map<String, Object> payload = new HashMap<>();
        payload.put(COPY_ID_KEY, copyId);
        payload.put(ConditionConstants.FIELD, request == null ? null : request.condition());
        return fromPayload(payload);
    }

    private ReturnCommand fromPayload(Map<String, Object> payload) {
        CopyCondition condition = conditionResolver.resolve((String) payload.get(ConditionConstants.FIELD));
        return ReturnCommandBuilder.aReturnCommand().copyId((Long) payload.get(COPY_ID_KEY)).condition(condition)
                .build();
    }
}
