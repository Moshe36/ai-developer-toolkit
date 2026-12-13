package com.example.tasktracker.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

import com.example.tasktracker.config.CommentProperties;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.service.CommentValidator;

class CommentInputValidationAspectTest {

    static class Target {

        @ValidatedCommentInput
        public String add(CommentCreateCommand command) {
            return "added";
        }
    }

    private Target proxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new Target());
        factory.addAspect(new CommentInputValidationAspect(new CommentValidator(new CommentProperties(10))));
        return factory.getProxy();
    }

    @Test
    void letsValidCommandsThrough() {
        assertThat(proxy().add(new CommentCreateCommand(1L, 1L, "fine"))).isEqualTo("added");
    }

    @Test
    void rejectsMissingAuthor() {
        assertThatThrownBy(() -> proxy().add(new CommentCreateCommand(1L, null, "fine")))
                .isInstanceOf(ValidationFailedException.class);
    }

    @Test
    void rejectsTooLongText() {
        assertThatThrownBy(() -> proxy().add(new CommentCreateCommand(1L, 1L, "x".repeat(11))))
                .isInstanceOf(ValidationFailedException.class);
    }
}
