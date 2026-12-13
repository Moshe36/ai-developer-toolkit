package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.domain.Member;
import com.example.library.event.LendingEvent;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class LostCopyProcessorTest {

    @Mock
    CopyService copyService;

    @Mock
    ApplicationEventPublisher events;

    @Mock
    MemberService memberService;

    @Spy
    CopyTransitionRules rules = new CopyTransitionRules();

    @InjectMocks
    LostCopyProcessor processor;

    private Copy copyWith(CopyStatus status) {
        Book book = new Book();
        book.setId(3L);
        Member member = new Member();
        member.setId(9L);
        Copy copy = new Copy();
        copy.setId(7L);
        copy.setBook(book);
        copy.setStatus(status);
        if (status == CopyStatus.CHECKED_OUT) {
            copy.setMember(member);
            copy.setCheckedOutAt(Instant.parse("2026-12-01T10:00:00Z"));
            copy.setDueAt(Instant.parse("2026-12-15T10:00:00Z"));
            copy.setRenewals(2);
        }
        return copy;
    }

    @Test
    void retiresCheckedOutCopyClearsLoanFieldsAndPublishesBorrowerEvent() {
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.CHECKED_OUT));
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));

        Copy result = processor.process(new LostCommand(7L));

        assertThat(result.getStatus()).isEqualTo(CopyStatus.RETIRED);
        assertThat(result.getMember()).isNull();
        assertThat(result.getCheckedOutAt()).isNull();
        assertThat(result.getDueAt()).isNull();
        assertThat(result.getRenewals()).isZero();
        assertThat(result.getHeldForMemberId()).isNull();
        verify(events).publishEvent(new LendingEvent(LendingAction.LOST, 7L, 9L));
    }

    @Test
    void availableCopyIsConflict() {
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.AVAILABLE));

        assertThatThrownBy(() -> processor.process(new LostCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_CHECKED_OUT));
        verify(copyService, never()).save(any(Copy.class));
    }

    @Test
    void heldCopyIsConflict() {
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.HELD));

        assertThatThrownBy(() -> processor.process(new LostCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_CHECKED_OUT));
    }

    @Test
    void retiredCopyIsConflict() {
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.RETIRED));

        assertThatThrownBy(() -> processor.process(new LostCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_RETIRED));
        verify(events, never()).publishEvent(any(Object.class));
    }
}
