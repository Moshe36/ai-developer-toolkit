package com.example.library.pickup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

class HeldCopiesApplicationServiceTest extends AbstractPickupUnitTestBase {

    @Mock
    private HeldCopiesService service;

    @InjectMocks
    private HeldCopiesApplicationService useCase;

    @Test
    void produceListDelegatesToTheService() {
        List<HeldCopyEntry> expected = List.of(entry(1, com.example.library.domain.CopyStatus.HELD, NOW.plusSeconds(5)));
        when(service.findHeld()).thenReturn(expected);

        assertThat(useCase.produceList()).isEqualTo(expected);
        verify(service).findHeld();
    }
}
