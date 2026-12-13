package com.example.library.overdue.adapter.out.event;

import java.time.Instant;

import com.example.library.event.OverdueReportEvent;
import com.example.library.overdue.port.out.PublishOverdueReportPort;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class SpringEventOverdueReportAdapter implements PublishOverdueReportPort {

    private final ApplicationEventPublisher events;

    public SpringEventOverdueReportAdapter(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    public void reportProduced(int entryCount, Instant reportedAt) {
        events.publishEvent(new OverdueReportEvent(entryCount, reportedAt));
    }
}
