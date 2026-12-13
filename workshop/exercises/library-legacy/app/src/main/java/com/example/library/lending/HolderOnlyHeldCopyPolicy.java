package com.example.library.lending;

import com.example.library.constants.HoldConstants;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class HolderOnlyHeldCopyPolicy implements HeldCopyPolicy {

    private final CopyTransitionRules rules;

    public HolderOnlyHeldCopyPolicy() {
        this(new CopyTransitionRules());
    }

    @Autowired
    public HolderOnlyHeldCopyPolicy(CopyTransitionRules rules) {
        this.rules = rules;
    }

    @Override
    public boolean isHeld(Copy copy) {
        return copy.getStatus() == CopyStatus.HELD;
    }

    @Override
    public CopyStatus checkout(Copy copy, Long memberId) {
        if (!memberId.equals(copy.getHeldForMemberId())) {
            throw new StateConflictException(ErrorCode.COPY_HELD,
                    HoldConstants.COPY_HELD_MESSAGE.formatted(copy.getId()), HoldConstants.FIELD_MEMBER_ID);
        }
        return rules.resultingStatus(LendingAction.CHECKOUT);
    }
}
