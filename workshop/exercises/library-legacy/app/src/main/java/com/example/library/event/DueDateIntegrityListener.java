package com.example.library.event;

import com.example.library.lending.LendingAction;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs before the audit listener and checks the due-date invariant of every lending event: a checkout or renewal
 * always carries a due date, every other action carries none. A violation aborts the surrounding transaction.
 */
@Component
public class DueDateIntegrityListener {

    @EventListener
    @Order(1)
    public void onLendingEvent(LendingEvent event) {
        boolean expectsDueDate = event.action() == LendingAction.CHECKOUT || event.action() == LendingAction.RENEW;
        if (expectsDueDate != (event.dueAt() != null)) {
            throw new IllegalStateException("Lending event " + event.action() + " for copy " + event.copyId()
                    + (expectsDueDate ? " has no due date." : " must not carry a due date."));
        }
    }
}
