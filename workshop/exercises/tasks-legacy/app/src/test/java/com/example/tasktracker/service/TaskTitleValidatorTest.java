package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;

class TaskTitleValidatorTest {

    @Test
    void returnsNonBlankTitleUnchanged() {
        assertThat(TaskTitleValidator.validate("  Docs ")).isEqualTo("  Docs ");
    }

    @Test
    void rejectsNullEmptyAndBlankTitles() {
        for (String title : new String[] {null, "", "   "}) {
            assertThatThrownBy(() -> TaskTitleValidator.validate(title))
                    .isInstanceOfSatisfying(ValidationFailedException.class, e -> {
                        assertThat(e.getCode()).isEqualTo("VALIDATION_FAILED");
                        assertThat(e.getField()).isEqualTo("title");
                        assertThat(e.getStatus().value()).isEqualTo(400);
                    });
        }
    }
}
