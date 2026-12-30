package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;

import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;
import com.example.library.service.CopyService;

import org.junit.jupiter.api.Test;

class OverdueCountingBlockRuleTest {

    private final Instant now = Instant.parse("2026-12-03T08:51:55Z");
    private final CopyService copyService = mock(CopyService.class);
    private final OverdueCountingBlockRule rule = new OverdueCountingBlockRule(copyService);

    @Test
    void memberWithoutOverdueCopiesIsNotBlocked() {
        when(copyService.countOverdueBy(2L, now)).thenReturn(0L);

        assertThatCode(() -> rule.verifyNotBlocked(2L, now)).doesNotThrowAnyException();
    }

    @Test
    void memberWithAnOverdueCopyIsBlockedOnMemberId() {
        when(copyService.countOverdueBy(2L, now)).thenReturn(1L);

        assertThatThrownBy(() -> rule.verifyNotBlocked(2L, now)).isInstanceOfSatisfying(StateConflictException.class,
                e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.MEMBER_HAS_OVERDUE_COPIES);
                    assertThat(e.getField()).isEqualTo("memberId");
                });
    }

    @Test
    void isBlockedReflectsTheOverdueCountAtTheGivenTime() {
        when(copyService.countOverdueBy(2L, now)).thenReturn(2L);
        when(copyService.countOverdueBy(3L, now)).thenReturn(0L);

        assertThat(rule.isBlocked(2L, now)).isTrue();
        assertThat(rule.isBlocked(3L, now)).isFalse();
    }

    @Test
    void disabledRuleNeverBlocks() {
        DisabledOverdueBlockRule disabled = new DisabledOverdueBlockRule();

        assertThat(disabled.enabled()).isFalse();
        assertThat(disabled.isBlocked(2L, now)).isFalse();
        assertThatCode(() -> disabled.verifyNotBlocked(2L, now)).doesNotThrowAnyException();
        assertThat(rule.enabled()).isTrue();
    }
}
