package com.example.library.condition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.library.domain.CopyCondition;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.InvalidFieldException;

import org.junit.jupiter.api.Test;

class ConditionResolverV2Test {

    private final ConditionResolverV2 resolver = new ConditionResolverV2(new ConditionStrategyRegistry(new ConditionStrategyFactory()));

    @Test
    void missingConditionIsGood() {
        assertThat(resolver.resolve(null)).isEqualTo(CopyCondition.GOOD);
    }

    @Test
    void knownNamesResolve() {
        assertThat(resolver.resolve("GOOD")).isEqualTo(CopyCondition.GOOD);
        assertThat(resolver.resolve("WORN")).isEqualTo(CopyCondition.WORN);
        assertThat(resolver.resolve("DAMAGED")).isEqualTo(CopyCondition.DAMAGED);
    }

    @Test
    void unknownNameIsAValidationErrorOnConditionField() {
        assertThatThrownBy(() -> resolver.resolve("BROKEN")).isInstanceOf(InvalidFieldException.class)
                .satisfies(e -> {
                    InvalidFieldException ex = (InvalidFieldException) e;
                    assertThat(ex.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                    assertThat(ex.getField()).isEqualTo("condition");
                    assertThat(ex.getMessage()).isEqualTo("Field 'condition' must be one of GOOD, WORN, DAMAGED.");
                });
    }

    @Test
    void acceptsTellsTheSameAsResolve() {
        assertThat(resolver.accepts(null)).isTrue();
        assertThat(resolver.accepts("WORN")).isTrue();
        assertThat(resolver.accepts("worn")).isFalse();
        assertThat(resolver.accepts("")).isFalse();
    }
}