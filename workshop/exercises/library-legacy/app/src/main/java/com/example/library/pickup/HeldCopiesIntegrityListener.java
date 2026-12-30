package com.example.library.pickup;

import java.util.List;

import com.example.library.domain.Copy;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Aborts the request if a listed copy is not held, names no member, has an ended hold or is out of order. */
@Component
public class HeldCopiesIntegrityListener {

    @EventListener
    @Order(1)
    public void onReported(HeldCopiesReportedEvent event) {
        List<HeldCopyEntry> entries = event.entries();
        for (int i = 0; i < entries.size(); i++) {
            Copy copy = entries.get(i).copy();
            if (copy.getStatus() != PickupConstants.REPORTED_STATUS || !HeldCopyRules.isRunning(copy, event.reportedAt())) {
                throw new IllegalStateException("Copy " + copy.getId() + " is not an active hold at "
                        + event.reportedAt());
            }
            if (i > 0 && HeldCopyOrdering.SOONEST_EXPIRY_FIRST.compare(entries.get(i - 1), entries.get(i)) > 0) {
                throw new IllegalStateException("Held copies are not in expiry order at copy " + copy.getId());
            }
        }
    }
}
