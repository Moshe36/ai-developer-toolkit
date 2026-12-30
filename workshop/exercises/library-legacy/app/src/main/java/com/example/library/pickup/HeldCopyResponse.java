package com.example.library.pickup;

import java.time.Instant;

public record HeldCopyResponse(Long bookId, String bookTitle, Long copyId, Long memberId, String memberName,
        Instant holdExpiresAt) {
}
