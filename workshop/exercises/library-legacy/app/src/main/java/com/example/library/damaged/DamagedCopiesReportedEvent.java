package com.example.library.damaged;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;

public record DamagedCopiesReportedEvent(List<Copy> copies, Instant reportedAt) {

    public int copyCount() {
        return copies.size();
    }
}