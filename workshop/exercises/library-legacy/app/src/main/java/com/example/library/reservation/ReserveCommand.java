package com.example.library.reservation;

/** {@code editionBookId} optionally names a different edition (same title and author) of the requested book. */
public record ReserveCommand(Long bookId, Long memberId, Long editionBookId) {

    public ReserveCommand(Long bookId, Long memberId) {
        this(bookId, memberId, null);
    }
}
