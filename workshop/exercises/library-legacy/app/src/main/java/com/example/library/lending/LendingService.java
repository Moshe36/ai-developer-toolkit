package com.example.library.lending;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;

public interface LendingService {

    default Copy checkout(Long copyId, Long memberId) {
        return checkout(copyId, memberId, null);
    }

    Copy checkout(Long copyId, Long memberId, Long loanDays);

    default Copy giveBack(Long copyId) {
        return giveBack(copyId, ConditionConstants.DEFAULT_CONDITION);
    }

    Copy giveBack(Long copyId, CopyCondition condition);

    Copy retire(Long copyId);

    Copy renew(Long copyId);

    Copy reportLost(Long copyId);
}
