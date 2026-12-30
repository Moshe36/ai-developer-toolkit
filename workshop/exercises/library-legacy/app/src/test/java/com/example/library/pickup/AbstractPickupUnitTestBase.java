package com.example.library.pickup;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/** Shared fixtures for the Mockito unit tests of the pickup notices (held copies) area. */
@ExtendWith(MockitoExtension.class)
abstract class AbstractPickupUnitTestBase {

    protected static final Instant NOW = Instant.parse("2026-12-03T08:51:55Z");
    protected static final long HOLDER_ID = 5L;
    protected static final String HOLDER_NAME = "Ada";

    protected final Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);

    protected static Copy heldCopy(long id, CopyStatus status, Instant expiresAt) {
        Copy copy = new Copy();
        copy.setId(id);
        copy.setStatus(status);
        copy.setHeldForMemberId(HOLDER_ID);
        copy.setHoldExpiresAt(expiresAt);
        return copy;
    }

    protected static HeldCopyEntry entry(long id, CopyStatus status, Instant expiresAt) {
        return new HeldCopyEntry(heldCopy(id, status, expiresAt), HOLDER_NAME);
    }

    protected static HeldCopiesReportedEvent eventOf(HeldCopyEntry... entries) {
        return new HeldCopiesReportedEvent(java.util.List.of(entries), NOW);
    }
}
