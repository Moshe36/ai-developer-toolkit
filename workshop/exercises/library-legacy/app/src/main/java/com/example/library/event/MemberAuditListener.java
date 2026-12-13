package com.example.library.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class MemberAuditListener {

    private static final Logger log = LoggerFactory.getLogger(MemberAuditListener.class);

    @EventListener
    public void onMemberUpdated(MemberUpdatedEvent event) {
        log.info("Member audit: memberId={} updated", event.memberId());
    }

    @EventListener
    public void onMemberRemoved(MemberRemovedEvent event) {
        log.info("Member audit: memberId={} removed", event.memberId());
    }
}
