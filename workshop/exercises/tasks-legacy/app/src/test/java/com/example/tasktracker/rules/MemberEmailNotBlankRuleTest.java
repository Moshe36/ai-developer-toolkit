package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;

class MemberEmailNotBlankRuleTest {

    private final MemberEmailNotBlankRule rule = new MemberEmailNotBlankRule();

    @Test
    void acceptsNonBlankEmail() {
        assertThatCode(() -> rule.check("ada@example.com")).doesNotThrowAnyException();
    }

    @Test
    void rejectsNullEmptyAndBlankOnEmailField() {
        for (String email : new String[] {null, "", "   "}) {
            assertThatThrownBy(() -> rule.check(email))
                    .isInstanceOfSatisfying(ValidationFailedException.class, e -> {
                        assertThat(e.getField()).isEqualTo("email");
                        assertThat(e.getMessage()).isEqualTo("Field 'email' must not be blank.");
                    });
        }
    }

    @Test
    void chainRunsEveryRuleAndReturnsTheEmail() {
        MemberEmailRuleChain chain = new MemberEmailRuleChain(List.of(rule));
        assertThat(chain.check("ada@example.com")).isEqualTo("ada@example.com");
        assertThatThrownBy(() -> chain.check(" ")).isInstanceOf(ValidationFailedException.class);
    }
}
