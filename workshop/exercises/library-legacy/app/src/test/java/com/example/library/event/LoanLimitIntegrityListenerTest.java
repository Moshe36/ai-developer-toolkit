package com.example.library.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import com.example.library.domain.CopyStatus;
import com.example.library.domain.Member;
import com.example.library.domain.MemberType;
import com.example.library.lending.LendingAction;
import com.example.library.lending.LendingRulesProperties;
import com.example.library.lending.LoanLimitPolicy;
import com.example.library.repository.CopyRepository;
import com.example.library.repository.MemberRepository;

import org.junit.jupiter.api.Test;

class LoanLimitIntegrityListenerTest {

    private final CopyRepository copies = mock(CopyRepository.class);
    private final MemberRepository members = mock(MemberRepository.class);
    private final LoanLimitIntegrityListener listener = new LoanLimitIntegrityListener(copies,
            new LoanLimitPolicy(LendingRulesProperties.defaults()), members);
    private final Instant due = Instant.parse("2026-12-17T08:51:55Z");

    private void memberOfType(long id, MemberType type) {
        Member member = new Member();
        member.setId(id);
        member.setType(type);
        when(members.findById(id)).thenReturn(Optional.of(member));
    }

    @Test
    void seniorAndStaffLimitsAreHigher() {
        memberOfType(2L, MemberType.SENIOR);
        memberOfType(3L, MemberType.STAFF);
        when(copies.countByMemberIdAndStatus(2L, CopyStatus.CHECKED_OUT)).thenReturn(8L);
        when(copies.countByMemberIdAndStatus(3L, CopyStatus.CHECKED_OUT)).thenReturn(13L);

        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.CHECKOUT, 1L, 2L, due)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.CHECKOUT, 1L, 3L, due)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void checkoutUpToTheLimitIsAccepted() {
        memberOfType(2L, MemberType.STANDARD);
        when(copies.countByMemberIdAndStatus(2L, CopyStatus.CHECKED_OUT)).thenReturn(5L);

        assertThatCode(() -> listener.onLendingEvent(new LendingEvent(LendingAction.CHECKOUT, 1L, 2L, due)))
                .doesNotThrowAnyException();
    }

    @Test
    void checkoutBeyondTheLimitIsRefused() {
        memberOfType(2L, MemberType.STANDARD);
        when(copies.countByMemberIdAndStatus(2L, CopyStatus.CHECKED_OUT)).thenReturn(6L);

        assertThatThrownBy(() -> listener.onLendingEvent(new LendingEvent(LendingAction.CHECKOUT, 1L, 2L, due)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void returnAndRetireAreNotCounted() {
        listener.onLendingEvent(new LendingEvent(LendingAction.RETURN, 1L, 2L));
        listener.onLendingEvent(new LendingEvent(LendingAction.RETIRE, 1L, null));

        verifyNoInteractions(copies);
    }
}