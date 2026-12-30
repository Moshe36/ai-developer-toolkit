package com.example.library.lending;

import java.math.BigDecimal;

import com.example.library.balance.MemberBalanceService;
import com.example.library.balance.MemberBalanceUtils;
import com.example.library.constants.FeeLimitConstants;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;
import com.example.library.latefee.LateFeeUtils;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Refuses a checkout with {@code 409 MEMBER_FEE_LIMIT_REACHED} while the member's outstanding balance, asked from the
 * active {@link MemberBalanceService}, is at or above {@code library.lending.fee-limit.limit} (5.00). A balance below the
 * limit never blocks. Active unless {@code library.lending.fee-limit.enabled} is false.
 */
@Component
@ConditionalOnProperty(prefix = "library.lending.fee-limit", name = "enabled", havingValue = "true",
        matchIfMissing = true)
public class BalanceThresholdFeeBlockRule implements MemberFeeBlockRule {

    private final MemberBalanceService balances;
    private final BigDecimal limit;

    public BalanceThresholdFeeBlockRule(MemberBalanceService balances, LendingRulesProperties properties) {
        this.balances = balances;
        this.limit = LateFeeUtils.exactScale(properties.getFeeLimit().getLimit());
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public boolean isBlocked(Long memberId) {
        return isAtOrAboveLimit(balances.balanceOf(memberId));
    }

    @Override
    public void verifyNotBlocked(Long memberId) {
        BigDecimal balance = balances.balanceOf(memberId);
        if (isAtOrAboveLimit(balance)) {
            throw new StateConflictException(ErrorCode.MEMBER_FEE_LIMIT_REACHED,
                    FeeLimitConstants.MEMBER_BLOCKED_MESSAGE.formatted(memberId, balance, limit),
                    FeeLimitConstants.FIELD_MEMBER_ID);
        }
    }

    private boolean isAtOrAboveLimit(BigDecimal balance) {
        return MemberBalanceUtils.isAtOrAbove(balance, limit);
    }
}
