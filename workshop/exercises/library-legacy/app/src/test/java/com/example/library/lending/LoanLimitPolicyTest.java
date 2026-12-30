package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.library.domain.MemberType;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;

import org.junit.jupiter.api.Test;

class LoanLimitPolicyTest {

    private final LoanLimitPolicy policy = new LoanLimitPolicy(LendingRulesProperties.defaults());

    @Test
    void defaultLimitIsFive() {
        assertThat(policy.maxCheckedOut()).isEqualTo(5);
    }

    @Test
    void fourCopiesOnLoanStillAllowAnother() {
        assertThat(policy.allowsAnother(4)).isTrue();
        assertThatCode(() -> policy.verifyCanBorrowAnother(1L, 4)).doesNotThrowAnyException();
    }

    @Test
    void fiveCopiesOnLoanRefuseAnother() {
        assertThat(policy.allowsAnother(5)).isFalse();
        assertThatThrownBy(() -> policy.verifyCanBorrowAnother(7L, 5))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.LOAN_LIMIT_REACHED);
                    assertThat(e.getField()).isEqualTo("memberId");
                    assertThat(e.getMessage()).isEqualTo("Member 7 already has 5 copies checked out.");
                });
    }

    @Test
    void withinLimitIncludesTheLimitItself() {
        assertThat(policy.isWithinLimit(5)).isTrue();
        assertThat(policy.isWithinLimit(6)).isFalse();
    }

    @Test
    void limitComesFromProperties() {
        LendingRulesProperties properties = LendingRulesProperties.defaults();
        properties.getMemberLimit().setMaxCheckedOut(2);

        LoanLimitPolicy custom = new LoanLimitPolicy(properties);

        assertThat(custom.allowsAnother(1)).isTrue();
        assertThat(custom.allowsAnother(2)).isFalse();
    }

    @Test
    void limitsPerMemberTypeAre5And8And12() {
        assertThat(policy.maxCheckedOut(MemberType.STANDARD)).isEqualTo(5);
        assertThat(policy.maxCheckedOut(MemberType.SENIOR)).isEqualTo(8);
        assertThat(policy.maxCheckedOut(MemberType.STAFF)).isEqualTo(12);
        assertThat(policy.allowsAnother(MemberType.SENIOR, 7)).isTrue();
        assertThat(policy.allowsAnother(MemberType.SENIOR, 8)).isFalse();
        assertThat(policy.isWithinLimit(MemberType.STAFF, 12)).isTrue();
        assertThat(policy.isWithinLimit(MemberType.STAFF, 13)).isFalse();
    }

    @Test
    void refusalNamesTheLimitOfTheType() {
        assertThatThrownBy(() -> policy.verifyCanBorrowAnother(7L, MemberType.STAFF, 12))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.LOAN_LIMIT_REACHED);
                    assertThat(e.getField()).isEqualTo("memberId");
                    assertThat(e.getMessage()).isEqualTo("Member 7 already has 12 copies checked out.");
                });
    }

    @Test
    void typeLimitsComeFromProperties() {
        LendingRulesProperties properties = LendingRulesProperties.defaults();
        properties.getMemberLimit().getByType().put(MemberType.SENIOR, 9);

        assertThat(new LoanLimitPolicy(properties).maxCheckedOut(MemberType.SENIOR)).isEqualTo(9);
    }

    @Test
    void typeLimitBelowOneIsRejected() {
        LendingRulesProperties properties = LendingRulesProperties.defaults();
        properties.getMemberLimit().getByType().put(MemberType.STAFF, 0);

        assertThatThrownBy(() -> new LoanLimitPolicy(properties)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void limitBelowOneIsRejected() {
        LendingRulesProperties properties = LendingRulesProperties.defaults();
        properties.getMemberLimit().setMaxCheckedOut(0);

        assertThatThrownBy(() -> new LoanLimitPolicy(properties)).isInstanceOf(IllegalStateException.class);
    }
}