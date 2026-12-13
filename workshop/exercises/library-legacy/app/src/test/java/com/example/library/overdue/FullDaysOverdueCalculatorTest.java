package com.example.library.overdue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class FullDaysOverdueCalculatorTest {

    private final FullDaysOverdueCalculator calculator = new FullDaysOverdueCalculator();
    private final Instant now = Instant.parse("2026-12-03T08:51:55Z");

    @Test
    void dueInThePastIsOverdue() {
        assertTrue(calculator.isOverdue(now.minusSeconds(1), now));
    }

    @Test
    void dueExactlyNowOrLaterIsNotOverdue() {
        assertFalse(calculator.isOverdue(now, now));
        assertFalse(calculator.isOverdue(now.plusSeconds(1), now));
        assertFalse(calculator.isOverdue(null, now));
    }

    @Test
    void countsOnlyFullDays() {
        assertEquals(0, calculator.daysOverdue(now.minusSeconds(86_399), now));
        assertEquals(1, calculator.daysOverdue(now.minusSeconds(86_400), now));
        assertEquals(13, calculator.daysOverdue(Instant.parse("2026-11-20T08:51:55Z"), now));
        assertEquals(0, calculator.daysOverdue(now.plusSeconds(5), now));
    }
}
