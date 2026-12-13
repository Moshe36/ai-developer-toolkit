package com.example.library.lending;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.CopyCondition;

public record ReturnCommand(Long copyId, CopyCondition condition) {

    public ReturnCommand {
        condition = condition == null ? ConditionConstants.DEFAULT_CONDITION : condition;
    }

    public ReturnCommand(Long copyId) {
        this(copyId, ConditionConstants.DEFAULT_CONDITION);
    }
}