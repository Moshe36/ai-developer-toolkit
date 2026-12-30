package com.example.library.hold;

import java.time.Clock;
import java.time.Instant;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Ends expired holds in the background too, so a copy is freed even when nobody asks for it. */
@Component
@ConditionalOnProperty(prefix = "library.lending.hold", name = "scheduler-enabled", havingValue = "true",
        matchIfMissing = true)
public class HoldExpiryScheduler {

    private final HoldExpiryService expiry;
    private final Clock clock;

    public HoldExpiryScheduler(HoldExpiryService expiry, Clock clock) {
        this.expiry = expiry;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${library.lending.hold.expiry-interval-ms:60000}")
    public void expireDueHolds() {
        expiry.expireDueHolds(Instant.now(clock));
    }
}
