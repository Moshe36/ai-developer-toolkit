package com.example.library.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import com.example.library.lending.LendingAction;

import org.junit.jupiter.api.Test;

class DueDateIntegrityListenerTest {

    private final DueDateIntegrityListener listener = new DueDateIntegrityListener();
    private final Instant due = Instant.parse("2026-12-17T08:51:55Z");

    @Test
    void checkoutWithDueDateIsAccepted() {
        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.CHECKOUT, 1L, 2L, due)))
                .doesNotThrowAnyException();
    }

    @Test
    void checkoutWithoutDueDateIsRefused() {
        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.CHECKOUT, 1L, 2L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void renewalNeedsDueDate() {
        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RENEW, 1L, 2L, due)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RENEW, 1L, 2L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void returnAndRetireCarryNoDueDate() {
        assertThatCode(() -> {
            listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 1L, 2L));
            listener.onLendingEvent(new LendingEvent(LendingAction.RETIRE, 1L, null));
        }).doesNotThrowAnyException();
        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 1L, 2L, due)))
                .isInstanceOf(IllegalStateException.class);
    }
}
