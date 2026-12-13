package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZoneOffset;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;
import com.example.library.domain.CopyStatus;
import com.example.library.event.LendingEvent;
import com.example.library.domain.Member;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.hold.HoldService;
import com.example.library.service.CopyService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class ReturnProcessorV2Test {

    @Mock
    CopyService copyService;

    @Mock
    ApplicationEventPublisher events;

    @Spy
    CopyTransitionRules rules = new CopyTransitionRules();

    @Mock
    HoldService holds;

    ReturnProcessorV2 processor;

    @BeforeEach
    void setUp() {
        processor = new ReturnProcessorV2(copyService, rules, new CopyReturnApplier(), events, holds,
                Clock.fixed(Instant.parse("2026-12-03T08:51:55.123Z"), ZoneOffset.UTC));
    }

    private Copy checkedOutCopy() {
        Book book = new Book();
        book.setId(3L);
        Member member = new Member();
        member.setId(9L);
        Copy copy = new Copy();
        copy.setId(7L);
        copy.setBook(book);
        copy.setStatus(CopyStatus.CHECKED_OUT);
        copy.setMember(member);
        copy.setCheckedOutAt(Instant.parse("2026-12-01T00:00:00Z"));
        copy.setDueAt(Instant.parse("2026-12-15T00:00:00Z"));
        return copy;
    }

    @Test
    void returnClearsMemberAndTimestamp() {
        when(copyService.getForUpdate(7L)).thenReturn(checkedOutCopy());
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));

        Copy result = processor.process(new ReturnCommand(7L));

        assertThat(result.getStatus()).isEqualTo(CopyStatus.AVAILABLE);
        assertThat(result.getMember()).isNull();
        assertThat(result.getCheckedOutAt()).isNull();
        assertThat(result.getDueAt()).isNull();
        verify(rules).apply(LendingAction.RETURN, result);
    }

    @Test
    void returnRecordsTheConditionOnTheCopyAndInTheEvent() {
        when(copyService.getForUpdate(7L)).thenReturn(checkedOutCopy());
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));

        Copy result = processor.process(new ReturnCommand(7L, CopyCondition.DAMAGED));

        assertThat(result.getCondition()).isEqualTo(CopyCondition.DAMAGED);
        assertThat(result.getStatus()).isEqualTo(CopyStatus.AVAILABLE);
        verify(events).publishEvent(LendingEvent.returned(7L, 9L, CopyCondition.DAMAGED));
    }

    @Test
    void returnWithoutConditionLeavesTheCopyGood() {
        when(copyService.getForUpdate(7L)).thenReturn(checkedOutCopy());
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(processor.process(new ReturnCommand(7L)).getCondition()).isEqualTo(CopyCondition.GOOD);
    }

    @Test
    void returningHoldsTheCopyWhenAMemberIsWaiting() {
        when(copyService.getForUpdate(7L)).thenReturn(checkedOutCopy());
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));
        when(holds.placeHold(any(Copy.class), eq(Instant.parse("2026-12-03T08:51:55.123Z")))).thenAnswer(i -> {
            Copy held = i.getArgument(0);
            held.setStatus(CopyStatus.HELD);
            held.setHeldForMemberId(4L);
            return true;
        });

        Copy result = processor.process(new ReturnCommand(7L));

        assertThat(result.getStatus()).isEqualTo(CopyStatus.HELD);
        assertThat(result.getHeldForMemberId()).isEqualTo(4L);
        assertThat(result.getMember()).isNull();
    }

    @Test
    void returningAvailableCopyIsConflict() {
        Copy copy = checkedOutCopy();
        copy.setStatus(CopyStatus.AVAILABLE);
        when(copyService.getForUpdate(7L)).thenReturn(copy);

        assertThatThrownBy(() -> processor.process(new ReturnCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_CHECKED_OUT));
    }
}
