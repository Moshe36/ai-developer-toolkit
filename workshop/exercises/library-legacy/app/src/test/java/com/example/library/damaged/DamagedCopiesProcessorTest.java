package com.example.library.damaged;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.CopyStatus;
import com.example.library.repository.CopyRepository;

import org.junit.jupiter.api.Test;

class DamagedCopiesProcessorTest {

    private final CopyRepository copies = mock(CopyRepository.class);
    private final DamagedCopiesProcessor processor = new DamagedCopiesProcessor(copies);

    private Copy copy(long id, CopyCondition condition, CopyStatus status) {
        Copy copy = new Copy();
        copy.setId(id);
        copy.setCondition(condition);
        copy.setStatus(status);
        return copy;
    }

    @Test
    void keepsDamagedCopiesInIdOrderAndDropsOthers() {
        when(copies.findWithConditionExceptStatus(CopyCondition.DAMAGED, CopyStatus.RETIRED)).thenReturn(List.of(
                copy(5, CopyCondition.DAMAGED, CopyStatus.AVAILABLE),
                copy(2, CopyCondition.DAMAGED, CopyStatus.CHECKED_OUT),
                copy(3, CopyCondition.WORN, CopyStatus.AVAILABLE),
                copy(4, CopyCondition.DAMAGED, CopyStatus.RETIRED)));

        List<Copy> result = processor.process(new DamagedCopiesCommand(Instant.parse("2026-12-03T08:51:55Z")));

        assertThat(result).extracting(Copy::getId).containsExactly(2L, 5L);
    }

    @Test
    void nothingDamagedGivesAnEmptyList() {
        when(copies.findWithConditionExceptStatus(CopyCondition.DAMAGED, CopyStatus.RETIRED)).thenReturn(List.of());

        assertThat(processor.process(new DamagedCopiesCommand(Instant.now()))).isEmpty();
    }
}