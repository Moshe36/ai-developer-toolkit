package com.example.library.history;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.example.library.event.LendingEvent;
import com.example.library.lending.LendingAction;
import com.example.library.lending.ReplacementFeePolicy;

import org.springframework.stereotype.Component;

/** A lost report closes the open loan record of the copy with the lost marker and the replacement fee. */
@Component
public class LostLoanStrategy implements LoanRecordingStrategy {

    private final LoanHistoryService history;
    private final ReplacementFeePolicy replacementFees;
    private final Clock clock;

    public LostLoanStrategy(LoanHistoryService history, ReplacementFeePolicy replacementFees, Clock clock) {
        this.history = history;
        this.replacementFees = replacementFees;
        this.clock = clock;
    }

    @Override
    public LendingAction handles() {
        return LendingAction.LOST;
    }

    @Override
    public void record(LendingEvent event) {
        history.markLost(event.copyId(), Instant.now(clock).truncatedTo(ChronoUnit.SECONDS),
                replacementFees.replacementFee());
    }
}
