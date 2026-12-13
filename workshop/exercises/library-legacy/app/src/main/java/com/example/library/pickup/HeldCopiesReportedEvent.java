package com.example.library.pickup;

import java.time.Instant;
import java.util.List;

public record HeldCopiesReportedEvent(List<HeldCopyEntry> entries, Instant reportedAt) {

    public int entryCount() {
        return entries.size();
    }
}
