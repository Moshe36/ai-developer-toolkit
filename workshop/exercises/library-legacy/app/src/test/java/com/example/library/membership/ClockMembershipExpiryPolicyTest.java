package com.example.library.membership;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.example.library.domain.Member;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;

import org.junit.jupiter.api.Test;

class ClockMembershipExpiryPolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-03T08:51:55.789Z");

    private final MembershipExpiryPolicy policy = new ClockMembershipExpiryPolicy(Clock.fixed(NOW, ZoneOffset.UTC),
            new MembershipProperties());

    private Member memberExpiring(Instant at) {
        Member member = new Member();
        member.setId(3L);
        member.setExpiresAt(at);
        return member;
    }

    @Test
    void membershipEndsAtTheExpiryInstant() {
        assertThat(policy.isExpired(memberExpiring(NOW))).isTrue();
        assertThat(policy.isExpired(memberExpiring(NOW.minusSeconds(1)))).isTrue();
        assertThat(policy.isExpired(memberExpiring(NOW.plusSeconds(1)))).isFalse();
    }

    @Test
    void membersWithoutExpiryNeverExpire() {
        assertThat(policy.isExpired(memberExpiring(null))).isFalse();
        policy.verifyActive(memberExpiring(null));
    }

    @Test
    void verifyActiveRefusesExpiredMembersWithTheDistinctCode() {
        assertThatThrownBy(() -> policy.verifyActive(memberExpiring(NOW)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.MEMBERSHIP_EXPIRED);
                    assertThat(e.getField()).isEqualTo("memberId");
                });
    }

    @Test
    void initialExpiryIsOneYearAfterNowInWholeSeconds() {
        assertThat(policy.initialExpiry()).isEqualTo(Instant.parse("2027-12-03T08:51:55Z"));
    }

    @Test
    void requestedExpiryMustBeAfterNow() {
        assertThat(policy.requireFuture(Instant.parse("2026-12-03T08:51:56.900Z")))
                .isEqualTo(Instant.parse("2026-12-03T08:51:56Z"));
        for (Instant bad : new Instant[] { NOW, NOW.minusSeconds(5), Instant.parse("2026-12-03T08:51:55.999Z") }) {
            assertThatThrownBy(() -> policy.requireFuture(bad)).isInstanceOfSatisfying(LibraryException.class, e -> {
                assertThat(e.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                assertThat(e.getField()).isEqualTo("expiresAt");
            });
        }
    }

    @Test
    void expiryTextMustBeAnIsoInstant() {
        assertThat(ExpiresAtText.tryParse("2027-12-03T00:00:00Z")).contains(Instant.parse("2027-12-03T00:00:00Z"));
        assertThat(ExpiresAtText.tryParse("2027-12-03")).isEmpty();
        assertThat(ExpiresAtText.tryParse("")).isEmpty();
    }
}
