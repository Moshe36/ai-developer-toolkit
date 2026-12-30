package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.repository.MemberRepository;

@Component
public class MemberEmailChangeConsistencyListener {

    private static final Logger LOG = LoggerFactory.getLogger(MemberEmailChangeConsistencyListener.class);

    private final MemberRepository memberRepository;

    public MemberEmailChangeConsistencyListener(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Order(20)
    @EventListener
    @Transactional(readOnly = true)
    public void onEmailChanged(MemberEmailChangedEvent event) {
        boolean consistent = memberRepository.findById(event.memberId())
                .map(member -> event.newEmail().equals(member.getEmail()))
                .orElse(false);
        if (!consistent) {
            LOG.warn("Member {} does not carry the email announced by the email change event", event.memberId());
        }
    }
}
