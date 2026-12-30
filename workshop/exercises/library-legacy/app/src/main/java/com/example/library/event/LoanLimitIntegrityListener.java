package com.example.library.event;

import com.example.library.lending.LendingAction;
import com.example.library.lending.LoanLimitRule;
import com.example.library.repository.CopyRepository;
import com.example.library.repository.MemberRepository;
import com.example.library.domain.CopyStatus;
import com.example.library.domain.Member;
import com.example.library.domain.MemberType;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs after the loan history has been checked ({@code @Order(5)}) and re-counts the copies on loan of the member
 * who just borrowed one: they must not exceed the member loan limit. A violation aborts the surrounding
 * transaction.
 */
@Component
public class LoanLimitIntegrityListener {

    private final CopyRepository copies;
    private final LoanLimitRule policy;
    private final MemberRepository members;

    public LoanLimitIntegrityListener(CopyRepository copies, LoanLimitRule policy, MemberRepository members) {
        this.copies = copies;
        this.policy = policy;
        this.members = members;
    }

    @EventListener
    @Order(5)
    public void onLendingEvent(LendingEvent event) {
        if (event.action() != LendingAction.CHECKOUT) {
            return;
        }
        long checkedOut = copies.countByMemberIdAndStatus(event.memberId(), CopyStatus.CHECKED_OUT);
        MemberType type = members.findById(event.memberId()).map(Member::getType)
                .orElseThrow(() -> new IllegalStateException("Member " + event.memberId()
                        + " not found after checkout of copy " + event.copyId() + "."));
        if (!policy.isWithinLimit(type, checkedOut)) {
            throw new IllegalStateException("Member " + event.memberId() + " has " + checkedOut
                    + " copies checked out after checkout of copy " + event.copyId() + ", limit is "
                    + policy.maxCheckedOut(type) + ".");
        }
    }
}