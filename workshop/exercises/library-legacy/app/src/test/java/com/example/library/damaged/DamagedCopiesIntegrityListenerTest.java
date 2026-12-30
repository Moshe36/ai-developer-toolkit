package com.example.library.damaged;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.CopyStatus;

import org.junit.jupiter.api.Test;

class DamagedCopiesIntegrityListenerTest {

    private static final Instant NOW = Instant.parse("2026-12-03T08:51:55Z");

    private final DamagedCopiesIntegrityListener listener = new DamagedCopiesIntegrityListener();

    private Copy copy(long id, CopyCondition condition, CopyStatus status) {
        Copy copy = new Copy();
        copy.setId(id);
        copy.setCondition(condition);
        copy.setStatus(status);
        return copy;
    }

    @Test
    void acceptsDamagedCopiesInOrder() {
        assertDoesNotThrow(() -> listener.onReported(new DamagedCopiesReportedEvent(List.of(
                copy(1, CopyCondition.DAMAGED, CopyStatus.AVAILABLE),
                copy(2, CopyCondition.DAMAGED, CopyStatus.HELD)), NOW)));
    }

    @Test
    void refusesACopyThatIsNotDamaged() {
        assertThrows(IllegalStateException.class, () -> listener.onReported(new DamagedCopiesReportedEvent(
                List.of(copy(1, CopyCondition.WORN, CopyStatus.AVAILABLE)), NOW)));
    }

    @Test
    void refusesARetiredCopy() {
        assertThrows(IllegalStateException.class, () -> listener.onReported(new DamagedCopiesReportedEvent(
                List.of(copy(1, CopyCondition.DAMAGED, CopyStatus.RETIRED)), NOW)));
    }

    @Test
    void refusesCopiesOutOfOrder() {
        assertThrows(IllegalStateException.class, () -> listener.onReported(new DamagedCopiesReportedEvent(List.of(
                copy(2, CopyCondition.DAMAGED, CopyStatus.AVAILABLE),
                copy(1, CopyCondition.DAMAGED, CopyStatus.AVAILABLE)), NOW)));
    }
}