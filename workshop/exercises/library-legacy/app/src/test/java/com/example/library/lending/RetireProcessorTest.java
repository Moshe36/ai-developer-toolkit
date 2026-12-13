package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.event.LendingEvent;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.service.CopyService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class RetireProcessorTest {

    @Mock
    CopyService copyService;

    @Mock
    ApplicationEventPublisher events;

    @Spy
    CopyTransitionRules rules = new CopyTransitionRules();

    @InjectMocks
    RetireProcessor processor;

    private Copy copyWith(CopyStatus status) {
        Book book = new Book();
        book.setId(3L);
        Copy copy = new Copy();
        copy.setId(7L);
        copy.setBook(book);
        copy.setStatus(status);
        return copy;
    }

    @Test
    void retiresAvailableCopyAndPublishesEvent() {
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.AVAILABLE));
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));

        Copy result = processor.process(new RetireCommand(7L));

        assertThat(result.getStatus()).isEqualTo(CopyStatus.RETIRED);
        verify(events).publishEvent(new LendingEvent(LendingAction.RETIRE, 7L, null));
    }

    @Test
    void retiringRetiredCopyIsConflict() {
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.RETIRED));

        assertThatThrownBy(() -> processor.process(new RetireCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_RETIRED));
        verify(copyService, never()).save(any(Copy.class));
    }

    @Test
    void retiringCheckedOutCopyIsConflict() {
        when(copyService.getForUpdate(7L)).thenReturn(copyWith(CopyStatus.CHECKED_OUT));

        assertThatThrownBy(() -> processor.process(new RetireCommand(7L)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_AVAILABLE));
    }
}
