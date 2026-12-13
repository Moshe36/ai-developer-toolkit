package com.example.tasktracker.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.repository.MemberRepository;

@Component
public class MemberWipLimitChangeConsistencyListener {

    private static final Logger LOG = LoggerFactory.getLogger(MemberWipLimitChangeConsistencyListener.class);

    private final MemberRepository memberRepository;

    public MemberWipLimitChangeConsistencyListener(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Order(20)
    @EventListener
    @Transactional(readOnly = true)
    public void onWipLimitChanged(MemberWipLimitChangedEvent event) {
        boolean consistent = memberRepository.findWipLimitById(event.memberId())
                .map(stored -> stored == event.newLimit())
                .orElse(false);
        if (!consistent) {
            LOG.warn("Member {} does not carry the WIP limit announced by the limit change event",
                    event.memberId());
        }
    }
}