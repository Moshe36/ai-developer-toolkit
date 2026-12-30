package com.example.library.event;

import java.time.Instant;

/** A returned or released copy was reserved for the first member in the book's queue who has no copy yet. */
public record HoldPlacedEvent(Long copyId, Long bookId, Long memberId, Instant expiresAt) {
}
