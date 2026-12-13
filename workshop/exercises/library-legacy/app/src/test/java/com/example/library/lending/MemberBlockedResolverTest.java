package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.example.library.domain.Member;
import com.example.library.service.CopyService;

import org.junit.jupiter.api.Test;

class MemberBlockedResolverTest {

    private final Instant now = Instant.parse("2026-12-03T08:51:55Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final CopyService copyService = mock(CopyService.class);

    private Member member(long id) {
        Member member = new Member();
        member.setId(id);
        return member;
    }

    @Test
    void membersWithOverdueCopiesAreBlockedAtTheClockTime() {
        MemberBlockedResolver resolver = new MemberBlockedResolver(new OverdueCountingBlockRule(copyService), clock);
        when(copyService.countOverdueBy(1L, now)).thenReturn(1L);

        assertThat(resolver.isBlocked(member(1L))).isTrue();
        assertThat(resolver.isBlocked(member(2L))).isFalse();
    }

    @Test
    void nobodyIsBlockedWhileTheRuleIsSwitchedOff() {
        MemberBlockedResolver resolver = new MemberBlockedResolver(new DisabledOverdueBlockRule(), clock);

        assertThat(resolver.isBlocked(member(1L))).isFalse();
    }

    @Test
    void membersAtTheFeeLimitAreBlockedEvenWithoutOverdueCopies() {
        MemberFeeBlockRule feeRule = mock(MemberFeeBlockRule.class);
        MemberBlockedResolver resolver = new MemberBlockedResolver(new OverdueCountingBlockRule(copyService), feeRule,
                clock);
        when(feeRule.isBlocked(1L)).thenReturn(true);

        assertThat(resolver.isBlocked(member(1L))).isTrue();
        assertThat(resolver.isBlocked(member(2L))).isFalse();
    }

    @Test
    void feeBlockAppliesWhileTheOverdueBlockIsSwitchedOff() {
        MemberFeeBlockRule feeRule = mock(MemberFeeBlockRule.class);
        MemberBlockedResolver resolver = new MemberBlockedResolver(new DisabledOverdueBlockRule(), feeRule, clock);
        when(feeRule.isBlocked(1L)).thenReturn(true);

        assertThat(resolver.isBlocked(member(1L))).isTrue();
    }

    @Test
    void expiredMembershipBlocksEvenWithoutOverdueCopiesOrFees() {
        MemberBlockedResolver resolver = new MemberBlockedResolver(new DisabledOverdueBlockRule(), clock);
        Member expired = member(1L);
        expired.setExpiresAt(now);
        Member active = member(2L);
        active.setExpiresAt(now.plusSeconds(1));

        assertThat(resolver.isBlocked(expired)).isTrue();
        assertThat(resolver.isBlocked(active)).isFalse();
    }}
