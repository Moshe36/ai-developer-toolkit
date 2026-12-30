package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;

class MemberNameValidatorTest {

    @Test
    void acceptsNonBlankName() {
        assertThat(MemberNameValidator.validate("Ada King")).isEqualTo("Ada King");
    }

    @Test
    void rejectsBlankAndNull() {
        assertThatThrownBy(() -> MemberNameValidator.validate(" "))
                .isInstanceOf(ValidationFailedException.class)
                .hasMessage("Field 'name' must not be blank.");
        assertThatThrownBy(() -> MemberNameValidator.validate(null)).isInstanceOf(ValidationFailedException.class);
    }
}
