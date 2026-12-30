package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.config.LimitProperties;
import com.example.tasktracker.exception.ValidationFailedException;

class TaskDescriptionValidatorTest {

    private final TaskDescriptionValidator validator = new TaskDescriptionValidator(new LimitProperties(null));

    @Test
    void nullAndEmptyBecomeNull() {
        assertThat(validator.validate(null)).isNull();
        assertThat(validator.validate("")).isNull();
    }

    @Test
    void acceptsUpToTheLimit() {
        String text = "y".repeat(2000);
        assertThat(validator.validate(text)).isEqualTo(text);
    }

    @Test
    void rejectsOverTheLimitOnDescriptionField() {
        assertThatThrownBy(() -> validator.validate("y".repeat(2001)))
                .isInstanceOfSatisfying(ValidationFailedException.class,
                        e -> assertThat(e.getField()).isEqualTo("description"));
    }

    @Test
    void limitIsConfigurable() {
        TaskDescriptionValidator small = new TaskDescriptionValidator(new LimitProperties(5));
        assertThat(small.validate("12345")).isEqualTo("12345");
        assertThatThrownBy(() -> small.validate("123456")).isInstanceOf(ValidationFailedException.class);
    }
}