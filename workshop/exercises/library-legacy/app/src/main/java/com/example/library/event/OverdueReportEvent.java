package com.example.library.event;

import java.time.Instant;

public record OverdueReportEvent(int entryCount, Instant reportedAt) {
}
