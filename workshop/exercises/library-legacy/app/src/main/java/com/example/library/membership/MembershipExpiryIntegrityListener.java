package com.example.library.membership;

import com.example.library.domain.Member;
import com.example.library.repository.MemberRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs before the audit log ({@code @Order(1)}) and re-reads the member: the stored expiry must be the announced
 * one, otherwise the surrounding transaction is aborted. It never changes data.
 */
@Component
public class MembershipExpiryIntegrityListener {

    private final MemberRepository members;

    public MembershipExpiryIntegrityListener(MemberRepository members) {
        this.members = members;
    }

    @EventListener
    @Order(1)
    public void onExpiryChanged(MembershipExpiryChangedEvent event) {
        Member stored = members.findById(event.memberId()).orElseThrow(() -> new IllegalStateException(
                "Member " + event.memberId() + " not found after its expiry changed to " + event.to() + "."));
        if (!event.to().equals(stored.getExpiresAt())) {
            throw new IllegalStateException("Member " + event.memberId() + " expires at " + stored.getExpiresAt()
                    + " after a change to " + event.to() + ".");
        }
    }
}
