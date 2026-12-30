package com.example.library.overdue.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import com.example.library.overdue.OverdueEntry;
import com.example.library.overdue.OverdueService;

import org.junit.jupiter.api.Test;

class OverdueReportApplicationServiceTest {

    private final OverdueService overdueService = mock(OverdueService.class);
    private final OverdueReportApplicationService useCase = new OverdueReportApplicationService(overdueService);

    @Test
    void produceReportDelegatesToOverdueService() {
        List<OverdueEntry> expected = List.of();
        when(overdueService.findOverdue()).thenReturn(expected);

        assertEquals(expected, useCase.produceReport());
        verify(overdueService).findOverdue();
    }
}
