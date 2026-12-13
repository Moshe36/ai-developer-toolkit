package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.config.CommentProperties;
import com.example.tasktracker.exception.ValidationFailedException;

class CommentValidatorTest {

    private final CommentValidator validator = new CommentValidator(new CommentProperties(5));

    @Test
    void acceptsTextUpToTheLimit() {
        assertThat(validator.validateText("12345")).isEqualTo("12345");
    }

    @Test
    void rejectsTextOverTheLimit() {
        assertThatThrownBy(() -> validator.validateText("123456"))
                .isInstanceOfSatisfying(ValidationFailedException.class, e -> {
                    assertThat(e.getField()).isEqualTo("text");
                    assertThat(e.getMessage()).isEqualTo("Field 'text' must be at most 5 characters.");
                });
    }

    @Test
    void rejectsBlankAndMissingText() {
        assertThatThrownBy(() -> validator.validateText("  ")).isInstanceOf(ValidationFailedException.class);
        assertThatThrownBy(() -> validator.validateText(null)).isInstanceOf(ValidationFailedException.class);
    }

    @Test
    void rejectsMissingAuthorId() {
        assertThatThrownBy(() -> validator.validateAuthorId(null))
                .isInstanceOfSatisfying(ValidationFailedException.class,
                        e -> assertThat(e.getField()).isEqualTo("authorId"));
        assertThat(validator.validateAuthorId(3L)).isEqualTo(3L);
    }

    @Test
    void propertiesDefaultToOneThousandAndRejectOutOfRangeValues() {
        assertThat(new CommentProperties(null).maxTextLength()).isEqualTo(1000);
        assertThatThrownBy(() -> new CommentProperties(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CommentProperties(10001)).isInstanceOf(IllegalArgumentException.class);
    }
}
