package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.repository.MemberRepository;

@Component
public class MemberNameChangeConsistencyListener {

    private static final Logger LOG = LoggerFactory.getLogger(MemberNameChangeConsistencyListener.class);

    private final MemberRepository memberRepository;

    public MemberNameChangeConsistencyListener(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Order(20)
    @EventListener
    @Transactional(readOnly = true)
    public void onNameChanged(MemberNameChangedEvent event) {
        boolean consistent = memberRepository.findById(event.memberId())
                .map(member -> event.newName().equals(member.getName()))
                .orElse(false);
        if (!consistent) {
            LOG.warn("Member {} does not carry the name announced by the name change event", event.memberId());
        }
    }
}