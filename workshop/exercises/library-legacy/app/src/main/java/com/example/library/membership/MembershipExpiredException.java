package com.example.library.membership;

import java.time.Instant;

import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;

public class MembershipExpiredException extends StateConflictException {

    public MembershipExpiredException(Long memberId, Instant expiredAt) {
        super(ErrorCode.MEMBERSHIP_EXPIRED, "Membership of member %d expired at %s.".formatted(memberId, expiredAt),
                MembershipConstants.FIELD_MEMBER_ID);
    }
}
