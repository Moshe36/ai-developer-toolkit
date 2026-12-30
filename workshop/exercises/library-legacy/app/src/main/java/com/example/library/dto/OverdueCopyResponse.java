package com.example.library.dto;

import java.time.Instant;

public record OverdueCopyResponse(Long bookId, String bookTitle, Long copyId, Long memberId, String memberName,
        Instant dueAt, long daysOverdue) {
}
