package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;

class MemberNameNotBlankRuleTest {

    private final MemberNameNotBlankRule rule = new MemberNameNotBlankRule();

    @Test
    void acceptsNonBlankName() {
        assertThatCode(() -> rule.check("Ada King")).doesNotThrowAnyException();
    }

    @Test
    void rejectsNullEmptyAndBlankOnNameField() {
        for (String name : new String[] {null, "", "   "}) {
            assertThatThrownBy(() -> rule.check(name))
                    .isInstanceOfSatisfying(ValidationFailedException.class, e -> {
                        assertThat(e.getField()).isEqualTo("name");
                        assertThat(e.getMessage()).isEqualTo("Field 'name' must not be blank.");
                    });
        }
    }

    @Test
    void chainRunsEveryRuleAndReturnsTheName() {
        MemberNameRuleChain chain = new MemberNameRuleChain(List.of(rule));
        assertThat(chain.check("Ada")).isEqualTo("Ada");
        assertThatThrownBy(() -> chain.check(" ")).isInstanceOf(ValidationFailedException.class);
    }
}