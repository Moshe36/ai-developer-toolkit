package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.library.domain.MemberType;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.service.CopyService;

import org.junit.jupiter.api.Test;

class CountingLoanLimitCheckerTest {

    private final CopyService copyService = mock(CopyService.class);

    private LoanLimitChecker checker() {
        LoanLimitRule rule = new LoanLimitPolicy(LendingRulesProperties.defaults());
        return new CountingLoanLimitChecker(copyService, rule);
    }

    @Test
    void allowsTheFifthAndRefusesTheSixth() {
        when(copyService.countCheckedOutBy(3L)).thenReturn(4L);
        assertThatCode(() -> checker().verifyCanBorrowAnother(3L)).doesNotThrowAnyException();

        when(copyService.countCheckedOutBy(3L)).thenReturn(5L);
        assertThatThrownBy(() -> checker().verifyCanBorrowAnother(3L))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> org.assertj.core.api.Assertions.assertThat(e.getCode())
                                .isEqualTo(ErrorCode.LOAN_LIMIT_REACHED));
    }

    @Test
    void typedCheckUsesTheLimitOfTheType() {
        when(copyService.countCheckedOutBy(3L)).thenReturn(5L);
        assertThatCode(() -> checker().verifyCanBorrowAnother(3L, MemberType.SENIOR)).doesNotThrowAnyException();
        assertThatThrownBy(() -> checker().verifyCanBorrowAnother(3L, MemberType.STANDARD))
                .isInstanceOf(LibraryException.class);

        when(copyService.countCheckedOutBy(3L)).thenReturn(12L);
        assertThatThrownBy(() -> checker().verifyCanBorrowAnother(3L, MemberType.STAFF))
                .isInstanceOf(LibraryException.class);
    }
}
