package com.example.library.overdue.adapter.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.event.OverdueReportEvent;
import com.example.library.overdue.adapter.out.event.SpringEventOverdueReportAdapter;
import com.example.library.overdue.adapter.out.persistence.JpaOverdueCopiesAdapter;
import com.example.library.repository.CopyRepository;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class OverdueOutboundAdaptersTest {

    private final Instant now = Instant.parse("2026-12-03T08:51:55Z");

    @Test
    void persistenceAdapterQueriesCheckedOutCopies() {
        CopyRepository repository = mock(CopyRepository.class);
        List<Copy> copies = List.of(new Copy());
        when(repository.findOverdue(CopyStatus.CHECKED_OUT, now)).thenReturn(copies);

        assertEquals(copies, new JpaOverdueCopiesAdapter(repository).loadCheckedOutDueBefore(now));
    }

    @Test
    void eventAdapterPublishesReportEvent() {
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);

        new SpringEventOverdueReportAdapter(events).reportProduced(3, now);

        verify(events).publishEvent(new OverdueReportEvent(3, now));
    }
}
