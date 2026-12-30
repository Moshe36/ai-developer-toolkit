package com.example.library.event;

import java.math.BigDecimal;

import com.example.library.balance.MemberBalanceService;
import com.example.library.balance.MemberBalanceUtils;
import com.example.library.constants.FeeLimitConstants;
import com.example.library.lending.LendingAction;
import com.example.library.lending.LendingRulesProperties;
import com.example.library.lending.MemberFeeBlockRule;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs after {@link MemberBalanceIntegrityListener} ({@code @Order(8)}) and re-checks, after a checkout, that the
 * member's outstanding balance is below the fee limit. A violation aborts the surrounding transaction. Does nothing
 * while the fee block is switched off.
 */
@Component
public class MemberFeeIntegrityListener {

    private final MemberBalanceService balances;
    private final MemberFeeBlockRule rule;
    private final LendingRulesProperties properties;

    public MemberFeeIntegrityListener(MemberBalanceService balances, MemberFeeBlockRule rule,
            LendingRulesProperties properties) {
        this.balances = balances;
        this.rule = rule;
        this.properties = properties;
    }

    @EventListener
    @Order(9)
    public void onLendingEvent(LendingEvent event) {
        if (event.action() != LendingAction.CHECKOUT || !rule.enabled()) {
            return;
        }
        BigDecimal balance = balances.balanceOf(event.memberId());
        BigDecimal limit = properties.getFeeLimit().getLimit();
        if (MemberBalanceUtils.isAtOrAbove(balance, limit)) {
            throw new IllegalStateException(FeeLimitConstants.FEE_LIMIT_EXCEEDED_AFTER_CHECKOUT_MESSAGE
                    .formatted(event.memberId(), balance, event.copyId(), limit));
        }
    }
}
