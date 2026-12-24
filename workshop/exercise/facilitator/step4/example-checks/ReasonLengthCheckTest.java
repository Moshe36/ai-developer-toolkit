package com.example.library.fees.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ReasonLengthCheckTest {
    @Test
    void reasonLongerThan200IsRejectedRegardlessOfItsContents() {
        assertThat(WaiverReasonRule.firstViolation("x".repeat(201)))
                .contains(WaiverReasonRule.AT_MOST_MAX_LENGTH);
    }
}
