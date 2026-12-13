package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;

class MemberEmailValidatorTest {

    @Test
    void acceptsNonBlankEmail() {
        assertThat(MemberEmailValidator.validate("a@b.example")).isEqualTo("a@b.example");
    }

    @Test
    void rejectsBlankAndNull() {
        assertThatThrownBy(() -> MemberEmailValidator.validate(" "))
                .isInstanceOf(ValidationFailedException.class)
                .hasMessage("Field 'email' must not be blank.");
        assertThatThrownBy(() -> MemberEmailValidator.validate(null)).isInstanceOf(ValidationFailedException.class);
    }
}
