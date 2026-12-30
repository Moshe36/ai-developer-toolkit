package com.example.library.lending;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;

import org.springframework.stereotype.Component;

/** Takes a copy off its loan and records the condition of the return; the status is set by the caller. */
@Component
public class CopyReturnApplier {

    public void reset(Copy copy, CopyCondition condition) {
        copy.setMember(null);
        copy.setCheckedOutAt(null);
        copy.setDueAt(null);
        copy.setRenewals(0);
        copy.setCondition(condition == null ? ConditionConstants.DEFAULT_CONDITION : condition);
    }
}
