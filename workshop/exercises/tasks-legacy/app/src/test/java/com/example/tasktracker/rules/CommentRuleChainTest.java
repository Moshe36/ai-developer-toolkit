package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.config.CommentProperties;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.service.CommentCreateCommand;

class CommentRuleChainTest {

    private final CommentRuleChain chain = new CommentRuleChain(
            List.of(new CommentAuthorRequiredRule(), new CommentTextRule(new CommentProperties(5))));

    @Test
    void acceptsValidCommand() {
        CommentCreateCommand command = new CommentCreateCommand(1L, 2L, "fine");
        assertThat(chain.check(command)).isSameAs(command);
    }

    @Test
    void rejectsMissingAuthorBeforeBadText() {
        assertThatThrownBy(() -> chain.check(new CommentCreateCommand(1L, null, " ")))
                .isInstanceOf(ValidationFailedException.class).hasMessageContaining("authorId");
    }

    @Test
    void rejectsBlankAndTooLongText() {
        assertThatThrownBy(() -> chain.check(new CommentCreateCommand(1L, 2L, " ")))
                .isInstanceOf(ValidationFailedException.class);
        assertThatThrownBy(() -> chain.check(new CommentCreateCommand(1L, 2L, "123456")))
                .isInstanceOf(ValidationFailedException.class);
    }
}
