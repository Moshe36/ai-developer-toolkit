package com.example.library.overdue.port.out;

import java.time.Instant;

/** Outbound port: announces that an overdue report was produced. */
public interface PublishOverdueReportPort {

    void reportProduced(int entryCount, Instant reportedAt);
}
