package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.library.domain.Copy;

import org.junit.jupiter.api.Test;

class LendingServiceImplRenewTest {

    @SuppressWarnings("unchecked")
    private final Processor<RenewCommand, Copy> renewProcessor = mock(Processor.class);

    @SuppressWarnings("unchecked")
    private final LendingServiceImpl service = new LendingServiceImpl(mock(Processor.class), mock(Processor.class),
            mock(Processor.class), renewProcessor, mock(Processor.class));

    @Test
    void renewDelegatesToTheRenewProcessor() {
        Copy renewed = new Copy();
        when(renewProcessor.process(new RenewCommand(7L))).thenReturn(renewed);

        assertThat(service.renew(7L)).isSameAs(renewed);
        verify(renewProcessor).process(new RenewCommand(7L));
    }
}