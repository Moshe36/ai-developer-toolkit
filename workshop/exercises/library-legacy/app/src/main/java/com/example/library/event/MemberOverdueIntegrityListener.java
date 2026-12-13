package com.example.library.event;

import java.time.Instant;

import com.example.library.domain.CopyStatus;
import com.example.library.lending.LendingAction;
import com.example.library.lending.MemberOverdueBlockRule;
import com.example.library.repository.CopyRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs after {@link LoanLimitIntegrityListener} ({@code @Order(6)}) and re-checks, at the checkout time carried by the
 * event, that the member who just borrowed a copy holds no overdue copy. A violation aborts the surrounding
 * transaction. Does nothing while the overdue block is switched off.
 */
@Component
public class MemberOverdueIntegrityListener {

    private final CopyRepository copies;
    private final MemberOverdueBlockRule rule;

    public MemberOverdueIntegrityListener(CopyRepository copies, MemberOverdueBlockRule rule) {
        this.copies = copies;
        this.rule = rule;
    }

    @EventListener
    @Order(6)
    public void onLendingEvent(LendingEvent event) {
        if (event.action() != LendingAction.CHECKOUT || !rule.enabled()) {
            return;
        }
        Instant at = event.checkedOutAt();
        if (copies.existsByMemberIdAndStatusAndDueAtBefore(event.memberId(), CopyStatus.CHECKED_OUT, at)) {
            throw new IllegalStateException("Member " + event.memberId() + " has an overdue copy after checkout of copy "
                    + event.copyId() + ".");
        }
    }
}
