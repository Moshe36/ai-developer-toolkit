package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.event.LendingEvent;
import com.example.library.exception.ErrorCode;
import com.example.library.service.CopyService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class RenewProcessorBaseClassTest extends AbstractRenewalTestBase {

    @Mock
    CopyService copyService;

    @Mock
    ApplicationEventPublisher publisher;

    private RenewProcessor newProcessor() {
        return new RenewProcessor(copyService, new CopyTransitionRules(),
                new ConfiguredRenewalPolicy(LendingRulesProperties.defaults()), fixedClock, publisher);
    }

    @Test
    void firstRenewalMovesDueDateByFourteenDays() {
        Instant due = fixedNow.plusSeconds(60);
        when(copyService.getForUpdate(COPY_ID)).thenReturn(buildCopy(CopyStatus.CHECKED_OUT, 0, due));
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));

        Copy result = newProcessor().process(new RenewCommand(COPY_ID));

        Instant extended = due.plusSeconds(14L * 24 * 3600);
        assertThat(result.getDueAt()).isEqualTo(extended);
        assertThat(result.getRenewals()).isEqualTo(1);
        verify(publisher).publishEvent(new LendingEvent(LendingAction.RENEW, COPY_ID, MEMBER_ID, extended));
    }

    @Test
    void loanDueExactlyNowCanStillBeRenewed() {
        when(copyService.getForUpdate(COPY_ID)).thenReturn(buildCopy(CopyStatus.CHECKED_OUT, 0, fixedNow));
        when(copyService.save(any(Copy.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(newProcessor().process(new RenewCommand(COPY_ID)).getRenewals()).isEqualTo(1);
    }

    @Test
    void notCheckedOutCopiesAreRefusedAndNeverSaved() {
        when(copyService.getForUpdate(COPY_ID)).thenReturn(buildCopy(CopyStatus.AVAILABLE, 0, null));
        assertRefusedWith(() -> newProcessor().process(new RenewCommand(COPY_ID)), ErrorCode.COPY_NOT_CHECKED_OUT);

        when(copyService.getForUpdate(COPY_ID)).thenReturn(buildCopy(CopyStatus.RETIRED, 0, null));
        assertRefusedWith(() -> newProcessor().process(new RenewCommand(COPY_ID)), ErrorCode.COPY_RETIRED);

        verify(copyService, never()).save(any());
    }

    @Test
    void thirdRenewalAndOverdueRenewalAreRefused() {
        when(copyService.getForUpdate(COPY_ID))
                .thenReturn(buildCopy(CopyStatus.CHECKED_OUT, 2, fixedNow.plusSeconds(60)));
        assertRefusedWith(() -> newProcessor().process(new RenewCommand(COPY_ID)), ErrorCode.RENEWAL_LIMIT_REACHED);

        when(copyService.getForUpdate(COPY_ID))
                .thenReturn(buildCopy(CopyStatus.CHECKED_OUT, 0, fixedNow.minusSeconds(1)));
        assertRefusedWith(() -> newProcessor().process(new RenewCommand(COPY_ID)), ErrorCode.LOAN_OVERDUE);

        verify(copyService, never()).save(any());
    }
}
