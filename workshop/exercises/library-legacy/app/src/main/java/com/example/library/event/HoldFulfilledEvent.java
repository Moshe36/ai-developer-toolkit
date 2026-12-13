package com.example.library.event;

/** The member the copy was held for checked it out; their reservation is fulfilled. */
public record HoldFulfilledEvent(Long copyId, Long bookId, Long memberId) {
}
