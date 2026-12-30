package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;

import org.junit.jupiter.api.Test;

class CopyTransitionRulesTest {

    private final CopyTransitionRules rules = new CopyTransitionRules();

    private Copy copyWith(CopyStatus status) {
        Copy copy = new Copy();
        copy.setId(1L);
        copy.setStatus(status);
        return copy;
    }

    @Test
    void checkoutRequiresAvailable() {
        assertThat(rules.apply(LendingAction.CHECKOUT, copyWith(CopyStatus.AVAILABLE)))
                .isEqualTo(CopyStatus.CHECKED_OUT);
        assertThatThrownBy(() -> rules.apply(LendingAction.CHECKOUT, copyWith(CopyStatus.CHECKED_OUT)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_AVAILABLE));
    }

    @Test
    void retireRequiresAvailable() {
        assertThat(rules.apply(LendingAction.RETIRE, copyWith(CopyStatus.AVAILABLE)))
                .isEqualTo(CopyStatus.RETIRED);
        assertThatThrownBy(() -> rules.apply(LendingAction.RETIRE, copyWith(CopyStatus.CHECKED_OUT)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_AVAILABLE));
    }

    @Test
    void retiredCopyRefusesEveryAction() {
        for (LendingAction action : LendingAction.values()) {
            assertThatThrownBy(() -> rules.apply(action, copyWith(CopyStatus.RETIRED)))
                    .isInstanceOfSatisfying(LibraryException.class,
                            e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_RETIRED));
        }
    }

    @Test
    void renewRequiresCheckedOutAndKeepsStatus() {
        assertThat(rules.apply(LendingAction.RENEW, copyWith(CopyStatus.CHECKED_OUT)))
                .isEqualTo(CopyStatus.CHECKED_OUT);
        assertThatThrownBy(() -> rules.apply(LendingAction.RENEW, copyWith(CopyStatus.AVAILABLE)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_CHECKED_OUT));
    }

    @Test
    void lostRequiresCheckedOutAndRetires() {
        assertThat(rules.apply(LendingAction.LOST, copyWith(CopyStatus.CHECKED_OUT))).isEqualTo(CopyStatus.RETIRED);
        for (CopyStatus status : new CopyStatus[] { CopyStatus.AVAILABLE, CopyStatus.HELD }) {
            assertThatThrownBy(() -> rules.apply(LendingAction.LOST, copyWith(status)))
                    .isInstanceOfSatisfying(LibraryException.class,
                            e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_CHECKED_OUT));
        }
    }

    @Test
    void returnRequiresCheckedOut() {
        assertThat(rules.apply(LendingAction.RETURN, copyWith(CopyStatus.CHECKED_OUT)))
                .isEqualTo(CopyStatus.AVAILABLE);
        assertThatThrownBy(() -> rules.apply(LendingAction.RETURN, copyWith(CopyStatus.AVAILABLE)))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.COPY_NOT_CHECKED_OUT));
    }
}
