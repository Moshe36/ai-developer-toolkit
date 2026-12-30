package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
import com.example.library.event.HoldFulfilledEvent;
import com.example.library.event.LendingEvent;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

class CheckoutProcessorTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-03T08:51:55.123Z"), ZoneOffset.UTC);
    private CopyService copyService;
    private MemberService memberService;
    private ApplicationEventPublisher events;
    private CheckoutProcessor processor;

    @BeforeEach
    void setUp() {
        copyService = mock(CopyService.class);
        memberService = mock(MemberService.class);
        events = mock(ApplicationEventPublisher.class);
        processor = new CheckoutProcessor(copyService, memberService, new CopyTransitionRules(), clock, events);
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));
    }

    private Copy copy(CopyStatus status) {
        Book book = new Book();
        book.setId(5L);
        Copy copy = new Copy();
        copy.setId(1L);
        copy.setBook(book);
        copy.setStatus(status);
        return copy;
    }

    private Member member() {
        Member member = new Member();
        member.setId(2L);
        return member;
    }

    @Test
    void checksOutAvailableCopyUsingClock() {
        when(copyService.getForUpdate(1L)).thenReturn(copy(CopyStatus.AVAILABLE));
        when(memberService.getForUpdate(2L)).thenReturn(member());

        Copy result = processor.process(new CheckoutCommand(1L, 2L));

        assertThat(result.getStatus()).isEqualTo(CopyStatus.CHECKED_OUT);
        assertThat(result.getMember().getId()).isEqualTo(2L);
        assertThat(result.getCheckedOutAt()).isEqualTo(Instant.parse("2026-12-03T08:51:55Z"));
        assertThat(result.getDueAt()).isEqualTo(Instant.parse("2026-12-17T08:51:55Z"));
        ArgumentCaptor<LendingEvent> captor = ArgumentCaptor.forClass(LendingEvent.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new LendingEvent(LendingAction.CHECKOUT, 1L, 2L,
                Instant.parse("2026-12-17T08:51:55Z"), Instant.parse("2026-12-03T08:51:55Z")));
    }

    @Test
    void requestedLoanDaysSetTheDueDate() {
        when(copyService.getForUpdate(1L)).thenReturn(copy(CopyStatus.AVAILABLE));
        when(memberService.getForUpdate(2L)).thenReturn(member());

        Copy shortest = processor.process(new CheckoutCommand(1L, 2L, 1L));
        assertThat(shortest.getDueAt()).isEqualTo(Instant.parse("2026-12-04T08:51:55Z"));

        when(copyService.getForUpdate(1L)).thenReturn(copy(CopyStatus.AVAILABLE));
        Copy longest = processor.process(new CheckoutCommand(1L, 2L, 28L));
        assertThat(longest.getDueAt()).isEqualTo(Instant.parse("2026-12-31T08:51:55Z"));
    }

    @Test
    void loanDaysOutsideRangeAreRejectedBeforeAnythingIsLocked() {
        for (long days : new long[] { 0L, 29L, -1L }) {
            assertThatThrownBy(() -> processor.process(new CheckoutCommand(1L, 2L, days)))
                    .isInstanceOfSatisfying(LibraryException.class, e -> {
                        assertThat(e.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                        assertThat(e.getField()).isEqualTo("loanDays");
                    });
        }
        verify(copyService, never()).getForUpdate(any());
        verify(copyService, never()).save(any());
    }

    @Test
    void rejectsCopyThatIsAlreadyCheckedOut() {
        when(copyService.getForUpdate(1L)).thenReturn(copy(CopyStatus.CHECKED_OUT));
        when(memberService.getForUpdate(2L)).thenReturn(member());

        assertThatThrownBy(() -> processor.process(new CheckoutCommand(1L, 2L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_AVAILABLE));
        verify(copyService, never()).save(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void rejectsCheckoutWhenMemberAlreadyHasFiveCopiesOut() {
        when(copyService.getForUpdate(1L)).thenReturn(copy(CopyStatus.AVAILABLE));
        when(memberService.getForUpdate(2L)).thenReturn(member());
        when(copyService.countCheckedOutBy(2L)).thenReturn(5L);

        assertThatThrownBy(() -> processor.process(new CheckoutCommand(1L, 2L)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.LOAN_LIMIT_REACHED);
                    assertThat(e.getField()).isEqualTo("memberId");
                });
        verify(copyService, never()).save(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void allowsFifthCheckoutAndLeavesCopyUntouchedWhenRefused() {
        Copy first = copy(CopyStatus.AVAILABLE);
        when(copyService.getForUpdate(1L)).thenReturn(first);
        when(memberService.getForUpdate(2L)).thenReturn(member());
        when(copyService.countCheckedOutBy(2L)).thenReturn(4L);

        assertThat(processor.process(new CheckoutCommand(1L, 2L)).getStatus()).isEqualTo(CopyStatus.CHECKED_OUT);

        Copy second = copy(CopyStatus.AVAILABLE);
        when(copyService.getForUpdate(1L)).thenReturn(second);
        when(copyService.countCheckedOutBy(2L)).thenReturn(5L);
        assertThatThrownBy(() -> processor.process(new CheckoutCommand(1L, 2L))).isInstanceOf(LibraryException.class);
        assertThat(second.getStatus()).isEqualTo(CopyStatus.AVAILABLE);
        assertThat(second.getMember()).isNull();
    }

    @Test
    void copyStateIsReportedBeforeTheLoanLimit() {
        when(copyService.getForUpdate(1L)).thenReturn(copy(CopyStatus.RETIRED));
        when(memberService.getForUpdate(2L)).thenReturn(member());
        when(copyService.countCheckedOutBy(2L)).thenReturn(5L);

        assertThatThrownBy(() -> processor.process(new CheckoutCommand(1L, 2L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_RETIRED));
    }

    @Test
    void unknownMemberIsNotFound() {
        when(copyService.getForUpdate(1L)).thenReturn(copy(CopyStatus.AVAILABLE));
        when(memberService.getForUpdate(2L)).thenThrow(new ResourceNotFoundException("Member", 2L));

        assertThatThrownBy(() -> processor.process(new CheckoutCommand(1L, 2L)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(copyService, never()).save(any());
    }

    @Test
    void overdueMemberIsRefusedAndNothingIsChanged() {
        Copy copy = copy(CopyStatus.AVAILABLE);
        when(copyService.getForUpdate(1L)).thenReturn(copy);
        when(memberService.getForUpdate(2L)).thenReturn(member());
        when(copyService.countOverdueBy(2L, Instant.parse("2026-12-03T08:51:55.123Z"))).thenReturn(1L);

        assertThatThrownBy(() -> processor.process(new CheckoutCommand(1L, 2L)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.MEMBER_HAS_OVERDUE_COPIES);
                    assertThat(e.getField()).isEqualTo("memberId");
                });

        assertThat(copy.getStatus()).isEqualTo(CopyStatus.AVAILABLE);
        verify(copyService, never()).save(any(Copy.class));
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void heldCopyIsCheckedOutByTheMemberItIsHeldForAndFulfilsTheReservation() {
        Copy held = copy(CopyStatus.HELD);
        held.setHeldForMemberId(2L);
        held.setHoldExpiresAt(Instant.parse("2026-12-06T08:51:55Z"));
        when(copyService.getForUpdate(1L)).thenReturn(held);
        when(memberService.getForUpdate(2L)).thenReturn(member());

        Copy result = processor.process(new CheckoutCommand(1L, 2L));

        assertThat(result.getStatus()).isEqualTo(CopyStatus.CHECKED_OUT);
        assertThat(result.getHeldForMemberId()).isNull();
        assertThat(result.getHoldExpiresAt()).isNull();
        verify(events).publishEvent(new HoldFulfilledEvent(1L, 5L, 2L));
    }

    @Test
    void heldCopyIsRefusedForAnotherMember() {
        Copy held = copy(CopyStatus.HELD);
        held.setHeldForMemberId(8L);
        when(copyService.getForUpdate(1L)).thenReturn(held);
        when(memberService.getForUpdate(2L)).thenReturn(member());

        assertThatThrownBy(() -> processor.process(new CheckoutCommand(1L, 2L)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_HELD);
                    assertThat(e.getField()).isEqualTo("memberId");
                });
        assertThat(held.getStatus()).isEqualTo(CopyStatus.HELD);
        verify(copyService, never()).save(any(Copy.class));
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void memberAtTheFeeLimitIsRefusedAndNothingIsChanged() {
        MemberFeeBlockRule feeBlock = mock(MemberFeeBlockRule.class);
        org.mockito.Mockito.doThrow(new com.example.library.exception.StateConflictException(
                ErrorCode.MEMBER_FEE_LIMIT_REACHED, "Member 2 owes 5.00.", "memberId")).when(feeBlock)
                .verifyNotBlocked(2L);
        CheckoutProcessor feeProcessor = new CheckoutProcessor(copyService, memberService, new CopyTransitionRules(),
                clock, events, new LoanPeriodPolicy(LendingRulesProperties.defaults()), new DaysDueDateCalculator(),
                new LoanLimitPolicy(LendingRulesProperties.defaults()), mock(MemberOverdueBlockRule.class),
                new HolderOnlyHeldCopyPolicy(new CopyTransitionRules()), feeBlock);
        Copy copy = copy(CopyStatus.AVAILABLE);
        when(copyService.getForUpdate(1L)).thenReturn(copy);
        when(memberService.getForUpdate(2L)).thenReturn(member());

        assertThatThrownBy(() -> feeProcessor.process(new CheckoutCommand(1L, 2L)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.MEMBER_FEE_LIMIT_REACHED);
                    assertThat(e.getField()).isEqualTo("memberId");
                });

        assertThat(copy.getStatus()).isEqualTo(CopyStatus.AVAILABLE);
        verify(copyService, never()).save(any(Copy.class));
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void rejectsExpiredMemberBeforeTouchingTheCopy() {
        when(copyService.getForUpdate(1L)).thenReturn(copy(CopyStatus.AVAILABLE));
        Member expired = member();
        expired.setExpiresAt(Instant.parse("2026-12-03T08:51:55Z"));
        when(memberService.getForUpdate(2L)).thenReturn(expired);

        assertThatThrownBy(() -> processor.process(new CheckoutCommand(1L, 2L)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.MEMBERSHIP_EXPIRED);
                    assertThat(e.getField()).isEqualTo("memberId");
                });
        verify(copyService, never()).save(any());
        verify(events, never()).publishEvent(any(Object.class));
    }}
