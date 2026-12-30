package com.example.library.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;

import com.example.library.domain.CopyStatus;
import com.example.library.lending.DisabledOverdueBlockRule;
import com.example.library.lending.LendingAction;
import com.example.library.lending.MemberOverdueBlockRule;
import com.example.library.lending.OverdueCountingBlockRule;
import com.example.library.repository.CopyRepository;

import org.junit.jupiter.api.Test;

class MemberOverdueIntegrityListenerTest {

    private final CopyRepository copies = mock(CopyRepository.class);
    private final MemberOverdueBlockRule enabled = new OverdueCountingBlockRule(null);
    private final MemberOverdueIntegrityListener listener = new MemberOverdueIntegrityListener(copies, enabled);
    private final Instant out = Instant.parse("2026-12-03T08:51:55Z");
    private final Instant due = Instant.parse("2026-12-17T08:51:55Z");

    private LendingEvent checkout() {
        return new LendingEvent(LendingAction.CHECKOUT, 1L, 2L, due, out);
    }

    @Test
    void checkoutWithoutOverdueCopiesIsAccepted() {
        when(copies.existsByMemberIdAndStatusAndDueAtBefore(2L, CopyStatus.CHECKED_OUT, out)).thenReturn(false);

        assertThatCode(() -> listener.onLendingEvent(checkout())).doesNotThrowAnyException();
    }

    @Test
    void checkoutWithAnOverdueCopyIsRefused() {
        when(copies.existsByMemberIdAndStatusAndDueAtBefore(2L, CopyStatus.CHECKED_OUT, out)).thenReturn(true);

        assertThatThrownBy(() -> listener.onLendingEvent(checkout())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void otherActionsAreNotChecked() {
        listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 1L, 2L));
        listener.onLendingEvent(new LendingEvent(LendingAction.RENEW, 1L, 2L, due));

        verifyNoInteractions(copies);
    }

    @Test
    void doesNothingWhileTheBlockIsDisabled() {
        MemberOverdueIntegrityListener off = new MemberOverdueIntegrityListener(copies, new DisabledOverdueBlockRule());

        off.onLendingEvent(checkout());

        verifyNoInteractions(copies);
    }
}
