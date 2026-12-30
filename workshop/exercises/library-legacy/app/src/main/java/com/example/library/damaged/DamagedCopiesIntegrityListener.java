package com.example.library.damaged;

import java.util.List;

import com.example.library.domain.Copy;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Aborts the request if a listed copy is not damaged, is retired, or the copies are not in id order. */
@Component
public class DamagedCopiesIntegrityListener {

    @EventListener
    @Order(1)
    public void onReported(DamagedCopiesReportedEvent event) {
        List<Copy> copies = event.copies();
        for (int i = 0; i < copies.size(); i++) {
            Copy copy = copies.get(i);
            if (!DamagedCopyRules.isListed(copy)) {
                throw new IllegalStateException("Copy " + copy.getId() + " does not belong in the damaged list.");
            }
            if (i > 0 && copies.get(i - 1).getId() >= copy.getId()) {
                throw new IllegalStateException("Damaged copies are not in id order at copy " + copy.getId());
            }
        }
    }
}