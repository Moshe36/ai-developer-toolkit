package com.example.library.overdue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.event.OverdueReportEvent;
import com.example.library.repository.CopyRepository;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class OverdueServiceImplMockTest {

    private final Instant now = Instant.parse("2026-12-03T08:51:55Z");
    private final CopyRepository repository = mock(CopyRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final OverdueServiceImpl service = new OverdueServiceImpl(repository,
            new FullDaysOverdueCalculator(), Clock.fixed(now, ZoneOffset.UTC), events);

    @Test
    void queriesCheckedOutCopiesAtClockTimeAndPublishesReportEvent() {
        Copy late = new Copy();
        late.setId(1L);
        late.setDueAt(now.minusSeconds(2 * 86_400L + 10));
        when(repository.findOverdue(CopyStatus.CHECKED_OUT, now)).thenReturn(List.of(late));

        List<OverdueEntry> entries = service.findOverdue();

        assertEquals(1, entries.size());
        assertEquals(2, entries.get(0).daysOverdue());
        verify(events).publishEvent(new OverdueReportEvent(1, now));
    }

    @Test
    void emptyResultStillPublishesEventWithZeroEntries() {
        when(repository.findOverdue(CopyStatus.CHECKED_OUT, now)).thenReturn(List.of());

        assertEquals(List.of(), service.findOverdue());
        verify(events).publishEvent(new OverdueReportEvent(0, now));
    }
}
