package com.example.library.history;

import com.example.library.event.LendingEvent;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Keeps the loan history up to date from lending events. Runs after the due-date integrity check ({@code @Order(1)})
 * and the audit log ({@code @Order(2)}), inside the transaction of the lending processor, so a failure here
 * rolls the checkout or return back.
 */
@Component
public class LoanHistoryListener {

    private final LoanRecordingStrategyRegistry registry;

    public LoanHistoryListener(LoanRecordingStrategyRegistry registry) {
        this.registry = registry;
    }

    @EventListener
    @Order(3)
    public void onLendingEvent(LendingEvent event) {
        registry.find(event.action()).ifPresent(strategy -> strategy.record(event));
    }
}
