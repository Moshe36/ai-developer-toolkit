package com.example.library.pickup.adapter.out.event;

import java.time.Instant;
import java.util.List;

import com.example.library.pickup.HeldCopiesReportedEvent;
import com.example.library.pickup.HeldCopyEntry;
import com.example.library.pickup.port.out.PublishHeldCopiesReportPort;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class SpringEventHeldCopiesReportAdapter implements PublishHeldCopiesReportPort {

    private final ApplicationEventPublisher events;

    public SpringEventHeldCopiesReportAdapter(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    public void reportProduced(List<HeldCopyEntry> entries, Instant reportedAt) {
        events.publishEvent(new HeldCopiesReportedEvent(List.copyOf(entries), reportedAt));
    }
}
