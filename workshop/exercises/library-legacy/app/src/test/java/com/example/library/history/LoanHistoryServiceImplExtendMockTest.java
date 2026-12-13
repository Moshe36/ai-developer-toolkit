package com.example.library.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import com.example.library.domain.Loan;
import com.example.library.repository.LoanRepository;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LoanHistoryServiceImplExtendMockTest {

    @Mock
    LoanRepository loanRepository;

    @Mock
    CopyService copyService;

    @Mock
    MemberService memberService;

    private LoanHistoryServiceImpl service() {
        return new LoanHistoryServiceImpl(loanRepository, copyService, memberService);
    }

    @Test
    void extendMovesDueDateOfTheOpenLoanOnly() {
        Loan open = new Loan();
        open.setCopyId(7L);
        open.setMemberId(9L);
        open.setCheckedOutAt(Instant.parse("2026-12-03T08:51:55Z"));
        open.setDueAt(Instant.parse("2026-12-17T08:51:55Z"));
        when(loanRepository.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.of(open));
        when(loanRepository.save(any(Loan.class))).thenAnswer(i -> i.getArgument(0));

        Instant extended = Instant.parse("2026-12-31T08:51:55Z");
        Loan result = service().extend(7L, extended);

        assertThat(result.getDueAt()).isEqualTo(extended);
        assertThat(result.getReturnedAt()).isNull();
        assertThat(result.getCheckedOutAt()).isEqualTo(Instant.parse("2026-12-03T08:51:55Z"));
        verify(loanRepository).save(open);
    }

    @Test
    void extendWithoutOpenLoanFailsAndSavesNothing() {
        when(loanRepository.findByCopyIdAndReturnedAtIsNull(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().extend(7L, Instant.parse("2026-12-31T08:51:55Z")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Copy 7");
        verify(loanRepository, never()).save(any());
    }
}
