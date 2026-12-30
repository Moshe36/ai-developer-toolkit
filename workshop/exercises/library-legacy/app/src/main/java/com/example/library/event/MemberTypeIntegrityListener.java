package com.example.library.event;

import com.example.library.domain.Member;
import com.example.library.repository.MemberRepository;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs before the audit log ({@code @Order(1)}) and re-reads the member: the stored type must be the one the change
 * announced, otherwise the surrounding transaction is aborted. It never changes data. Open loans are not looked at:
 * lowering the type only matters for new checkouts.
 */
@Component
public class MemberTypeIntegrityListener {

    private final MemberRepository members;

    public MemberTypeIntegrityListener(MemberRepository members) {
        this.members = members;
    }

    @EventListener
    @Order(1)
    public void onMemberTypeChanged(MemberTypeChangedEvent event) {
        Member stored = members.findById(event.memberId()).orElseThrow(() -> new IllegalStateException(
                "Member " + event.memberId() + " not found after its type changed to " + event.to() + "."));
        if (stored.getType() != event.to()) {
            throw new IllegalStateException("Member " + event.memberId() + " has type " + stored.getType()
                    + " after a change to " + event.to() + ".");
        }
    }
}
