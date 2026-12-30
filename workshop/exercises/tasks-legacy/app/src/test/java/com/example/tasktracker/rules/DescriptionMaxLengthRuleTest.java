package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.config.LimitProperties;
import com.example.tasktracker.exception.ValidationFailedException;

class DescriptionMaxLengthRuleTest {

    private final DescriptionMaxLengthRule rule = new DescriptionMaxLengthRule(new LimitProperties(10));

    @Test
    void acceptsNullEmptyAndUpToTheLimit() {
        assertThatCode(() -> {
            rule.check(null);
            rule.check("");
            rule.check("0123456789");
        }).doesNotThrowAnyException();
    }

    @Test
    void rejectsLongerTextOnDescriptionField() {
        assertThatThrownBy(() -> rule.check("0123456789A"))
                .isInstanceOfSatisfying(ValidationFailedException.class, e -> {
                    assertThat(e.getField()).isEqualTo("description");
                    assertThat(e.getMessage()).isEqualTo("Field 'description' must be at most 10 characters.");
                });
    }

    @Test
    void chainRunsEveryRuleAndReturnsTheDescription() {
        TaskDescriptionRuleChain chain = new TaskDescriptionRuleChain(java.util.List.of(rule));
        assertThat(chain.check("ok")).isEqualTo("ok");
        assertThatThrownBy(() -> chain.check("x".repeat(11))).isInstanceOf(ValidationFailedException.class);
    }
}