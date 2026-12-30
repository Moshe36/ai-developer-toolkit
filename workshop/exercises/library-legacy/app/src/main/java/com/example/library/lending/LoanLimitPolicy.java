package com.example.library.lending;

import java.util.EnumMap;
import java.util.Map;

import com.example.library.constants.LoanLimitConstants;
import com.example.library.domain.MemberType;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;

import org.springframework.stereotype.Component;

/**
 * Member loan limit rule: how many copies one member may have checked out at once, read from
 * {@link LendingRulesProperties} ({@code library.lending.member-limit} in application.yml): {@code max-checked-out}
 * for {@code STANDARD} members and {@code by-type} for the others. Only copies currently on loan are counted.
 */
@Component
public class LoanLimitPolicy implements LoanLimitRule {

    private final int maxCheckedOut;
    private final Map<MemberType, Integer> limits = new EnumMap<>(MemberType.class);

    public LoanLimitPolicy(LendingRulesProperties properties) {
        LendingRulesProperties.MemberLimitRule rule = properties.getMemberLimit();
        this.maxCheckedOut = rule.getMaxCheckedOut();
        if (maxCheckedOut < 1) {
            throw new IllegalStateException("Inconsistent loan limit configuration: max-checked-out=" + maxCheckedOut);
        }
        for (MemberType type : MemberType.values()) {
            int limit = limitConfiguredFor(rule, type);
            if (limit < 1) {
                throw new IllegalStateException("Inconsistent loan limit configuration: " + type + "=" + limit);
            }
            limits.put(type, limit);
        }
    }

    private static int limitConfiguredFor(LendingRulesProperties.MemberLimitRule rule, MemberType type) {
        if (type == MemberType.STANDARD) {
            return rule.getMaxCheckedOut();
        }
        Integer configured = rule.getByType() == null ? null : rule.getByType().get(type);
        return configured != null ? configured : LoanLimitConstants.defaultFor(type);
    }

    @Override
    public int maxCheckedOut() {
        return maxCheckedOut;
    }

    /** Whether a member who already has {@code checkedOutNow} copies on loan may take one more. */
    @Override
    public boolean allowsAnother(long checkedOutNow) {
        return checkedOutNow < maxCheckedOut;
    }

    /** Whether a member holding {@code checkedOutNow} copies is within the limit. */
    @Override
    public boolean isWithinLimit(long checkedOutNow) {
        return checkedOutNow <= maxCheckedOut;
    }

    @Override
    public void verifyCanBorrowAnother(Long memberId, long checkedOutNow) {
        if (!allowsAnother(checkedOutNow)) {
            throw new StateConflictException(ErrorCode.LOAN_LIMIT_REACHED,
                    LoanLimitConstants.LIMIT_REACHED_MESSAGE.formatted(memberId, maxCheckedOut),
                    LoanLimitConstants.FIELD_MEMBER_ID);
        }
    }

    @Override
    public int maxCheckedOut(MemberType type) {
        return limits.get(type);
    }

    @Override
    public boolean allowsAnother(MemberType type, long checkedOutNow) {
        return checkedOutNow < maxCheckedOut(type);
    }

    @Override
    public boolean isWithinLimit(MemberType type, long checkedOutNow) {
        return checkedOutNow <= maxCheckedOut(type);
    }

    @Override
    public void verifyCanBorrowAnother(Long memberId, MemberType type, long checkedOutNow) {
        if (!allowsAnother(type, checkedOutNow)) {
            throw new StateConflictException(ErrorCode.LOAN_LIMIT_REACHED,
                    LoanLimitConstants.LIMIT_REACHED_MESSAGE.formatted(memberId, maxCheckedOut(type)),
                    LoanLimitConstants.FIELD_MEMBER_ID);
        }
    }
}
