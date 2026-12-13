package com.example.library.event;

import java.time.Instant;

/** The hold on a copy ran out before the member checked it out; their reservation was removed. */
public record HoldExpiredEvent(Long copyId, Long bookId, Long memberId, Instant expiresAt) {
}
