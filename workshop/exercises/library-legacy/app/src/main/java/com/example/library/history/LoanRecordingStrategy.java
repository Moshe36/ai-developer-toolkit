package com.example.library.history;

import com.example.library.event.LendingEvent;
import com.example.library.lending.LendingAction;

/** Reacts to one kind of lending event by updating the loan history. */
public interface LoanRecordingStrategy {

    LendingAction handles();

    void record(LendingEvent event);
}
