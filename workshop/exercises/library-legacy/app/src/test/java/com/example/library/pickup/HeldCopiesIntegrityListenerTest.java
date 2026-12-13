package com.example.library.pickup;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.library.domain.CopyStatus;

import org.junit.jupiter.api.Test;

class HeldCopiesIntegrityListenerTest extends AbstractPickupUnitTestBase {

    private final HeldCopiesIntegrityListener listener = new HeldCopiesIntegrityListener();

    @Test
    void acceptsActiveHoldsInOrder() {
        assertThatCode(() -> listener.onReported(eventOf(
                entry(1, CopyStatus.HELD, NOW.plusSeconds(1)), entry(2, CopyStatus.HELD, NOW.plusSeconds(2)))))
                .doesNotThrowAnyException();
    }

    @Test
    void refusesACopyThatIsNotHeld() {
        assertThatThrownBy(() -> listener.onReported(eventOf(entry(1, CopyStatus.AVAILABLE, NOW.plusSeconds(1)))))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Copy 1");
    }

    @Test
    void refusesAnEndedHold() {
        assertThatThrownBy(() -> listener.onReported(eventOf(entry(1, CopyStatus.HELD, NOW))))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Copy 1");
    }

    @Test
    void refusesEntriesOutOfOrder() {
        assertThatThrownBy(() -> listener.onReported(eventOf(
                entry(1, CopyStatus.HELD, NOW.plusSeconds(9)), entry(2, CopyStatus.HELD, NOW.plusSeconds(2)))))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("expiry order");
    }
}
