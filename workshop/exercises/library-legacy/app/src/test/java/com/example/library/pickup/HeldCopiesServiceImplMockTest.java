package com.example.library.pickup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.lending.Processor;
import com.example.library.pickup.port.out.PublishHeldCopiesReportPort;
import com.example.library.repository.CopyRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

class HeldCopiesServiceImplMockTest extends AbstractPickupUnitTestBase {

    @Mock
    private Processor<HeldCopiesCommand, List<HeldCopyEntry>> processor;
    @Mock
    private PublishHeldCopiesReportPort publisher;
    @Mock
    private CopyRepository copyRepository;

    private HeldCopiesServiceImpl service;

    @BeforeEach
    void createService() {
        service = new HeldCopiesServiceImpl(copyRepository, processor, publisher, fixedClock);
    }

    @Test
    void runsTheProcessorAtTheClockInstantAndPublishesTheResult() {
        List<HeldCopyEntry> entries = List.of(new HeldCopyEntry(new Copy(), HOLDER_NAME));
        when(processor.process(new HeldCopiesCommand(NOW))).thenReturn(entries);

        assertThat(service.findHeld()).isEqualTo(entries);
        verify(publisher).reportProduced(entries, NOW);
    }

    @Test
    void nothingHeldGivesEmptyList() {
        when(processor.process(new HeldCopiesCommand(NOW))).thenReturn(List.of());

        assertThat(service.findHeld()).isEmpty();
        verify(publisher).reportProduced(List.of(), NOW);
    }
}
