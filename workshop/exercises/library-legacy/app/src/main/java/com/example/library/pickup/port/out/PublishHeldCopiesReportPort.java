package com.example.library.pickup.port.out;

import java.time.Instant;
import java.util.List;

import com.example.library.pickup.HeldCopyEntry;

/** Outbound port: announces that a held copies list was produced. */
public interface PublishHeldCopiesReportPort {

    void reportProduced(List<HeldCopyEntry> entries, Instant reportedAt);
}
