package com.example.library.summary;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.library.domain.MemberType;
import com.example.library.lending.LoanLimitRule;

import org.junit.jupiter.api.Test;

class MemberSummaryListenersTest {

    private final LoanLimitRule rule = mock(LoanLimitRule.class);
    private final MemberSummaryIntegrityListener integrity = new MemberSummaryIntegrityListener(rule);

    @Test
    void acceptsConsistentSummaries() {
        when(rule.maxCheckedOut(MemberType.STANDARD)).thenReturn(5);

        assertThatCode(() -> integrity.onSummaryComputed(new MemberSummaryComputedEvent(1L, MemberType.STANDARD, 2, 1, 3)))
                .doesNotThrowAnyException();
        assertThatCode(() -> new MemberSummaryAuditListener()
                .onSummaryComputed(new MemberSummaryComputedEvent(1L, MemberType.STANDARD, 2, 1, 3))).doesNotThrowAnyException();
    }

    @Test
    void checksTheLimitOfTheMembersType() {
        when(rule.maxCheckedOut(MemberType.STAFF)).thenReturn(12);

        assertThatCode(() -> integrity.onSummaryComputed(new MemberSummaryComputedEvent(1L, MemberType.STAFF, 2, 1, 10)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> integrity.onSummaryComputed(new MemberSummaryComputedEvent(1L, MemberType.STAFF, 2, 1, 3)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesRemainingLoansThatDoNotMatchTheLimit() {
        when(rule.maxCheckedOut(MemberType.STANDARD)).thenReturn(5);

        assertThatThrownBy(() -> integrity.onSummaryComputed(new MemberSummaryComputedEvent(1L, MemberType.STANDARD, 2, 1, 4)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> integrity.onSummaryComputed(new MemberSummaryComputedEvent(1L, MemberType.STANDARD, 2, -1, 3)))
                .isInstanceOf(IllegalStateException.class);
    }
}
