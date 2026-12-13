package com.example.library.lending;

import java.time.Instant;

import com.example.library.constants.OverdueConstants;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;
import com.example.library.service.CopyService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Refuses a checkout with {@code 409 MEMBER_HAS_OVERDUE_COPIES} while the member has at least one {@code CHECKED_OUT}
 * copy whose due date is strictly before {@code now}, the same comparison the overdue report uses. Copies on loan
 * but not yet due never block. Active unless {@code library.lending.overdue-block.enabled} is false.
 */
@Component
@ConditionalOnProperty(prefix = "library.lending.overdue-block", name = "enabled", havingValue = "true",
        matchIfMissing = true)
public class OverdueCountingBlockRule implements MemberOverdueBlockRule {

    private final CopyService copyService;

    public OverdueCountingBlockRule(CopyService copyService) {
        this.copyService = copyService;
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public boolean isBlocked(Long memberId, Instant now) {
        return copyService.countOverdueBy(memberId, now) > 0;
    }

    @Override
    public void verifyNotBlocked(Long memberId, Instant now) {
        if (isBlocked(memberId, now)) {
            throw new StateConflictException(ErrorCode.MEMBER_HAS_OVERDUE_COPIES,
                    OverdueConstants.MEMBER_BLOCKED_MESSAGE.formatted(memberId), OverdueConstants.FIELD_MEMBER_ID);
        }
    }
}
