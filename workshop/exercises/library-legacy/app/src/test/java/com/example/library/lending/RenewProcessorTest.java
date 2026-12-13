package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.domain.Member;
import com.example.library.event.LendingEvent;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.service.CopyService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class RenewProcessorTest {

    private final Instant now = Instant.parse("2026-12-03T08:51:55Z");

    @Mock
    CopyService copyService;

    @Mock
    ApplicationEventPublisher events;

    private RenewProcessor processor() {
        return new RenewProcessor(copyService, new CopyTransitionRules(),
                new ConfiguredRenewalPolicy(LendingRulesProperties.defaults()), Clock.fixed(now, ZoneOffset.UTC),
                events);
    }

    private Copy copyWith(CopyStatus status, int renewals, Instant dueAt) {
        Book book = new Book();
        book.setId(3L);
        Member member = new Member();
        member.setId(9L);
        Copy copy = new Copy();
        copy.setId(7L);
        copy.setBook(book);
        copy.setStatus(status);
        copy.setRenewals(renewals);
        if (status == CopyStatus.CHECKED_OUT) {
            copy.setMember(member);
            copy.setCheckedOutAt(now.minusSeconds(86400));
            copy.setDueAt(dueAt);
        }
        return copy;
    }

    @Test
    void renewExtendsDueDateCountsRenewalAndPublishesEvent() {
        Instant due = now.plusSeconds(3600);
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.CHECKED_OUT, 1, due));
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));

        Copy result = processor().process(new RenewCommand(7L));

        Instant extended = Instant.parse("2026-12-17T09:51:55Z");
        assertThat(result.getDueAt()).isEqualTo(extended);
        assertThat(result.getRenewals()).isEqualTo(2);
        assertThat(result.getStatus()).isEqualTo(CopyStatus.CHECKED_OUT);
        verify(events).publishEvent(new LendingEvent(LendingAction.RENEW, 7L, 9L, extended));
    }

    @Test
    void availableCopyCannotBeRenewed() {
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.AVAILABLE, 0, null));

        assertThatThrownBy(() -> processor().process(new RenewCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_CHECKED_OUT));
        verify(copyService, never()).save(any());
    }

    @Test
    void retiredCopyCannotBeRenewed() {
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.RETIRED, 0, null));

        assertThatThrownBy(() -> processor().process(new RenewCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_RETIRED));
    }

    @Test
    void overdueAndExhaustedLoansAreRefusedWithoutChanges() {
        Copy overdue = copyWith(CopyStatus.CHECKED_OUT, 0, now.minusSeconds(1));
        when(copyService.getForUpdate(7L)).thenReturn(overdue);
        assertThatThrownBy(() -> processor().process(new RenewCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.LOAN_OVERDUE));
        assertThat(overdue.getRenewals()).isZero();

        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.CHECKED_OUT, 2, now.plusSeconds(60)));
        assertThatThrownBy(() -> processor().process(new RenewCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.RENEWAL_LIMIT_REACHED));
        verify(copyService, never()).save(any());
    }
}