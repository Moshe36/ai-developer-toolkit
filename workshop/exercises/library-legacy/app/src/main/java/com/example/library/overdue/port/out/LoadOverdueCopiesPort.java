package com.example.library.overdue.port.out;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;

/** Outbound port: loads the checked-out copies whose due date lies before the given instant, most overdue first. */
public interface LoadOverdueCopiesPort {

    List<Copy> loadCheckedOutDueBefore(Instant now);
}
