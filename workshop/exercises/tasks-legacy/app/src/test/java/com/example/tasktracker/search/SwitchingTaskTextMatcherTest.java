package com.example.tasktracker.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.domain.Task;

class SwitchingTaskTextMatcherTest {

    private final ApplicationContext context = mock(ApplicationContext.class);
    private final TaskTextMatcher original = mock(TaskTextMatcher.class);
    private final TaskTextMatcher v2 = mock(TaskTextMatcher.class);
    private final Task task = new Task();

    private FeatureProperties flag(boolean on) {
        return new FeatureProperties(false, false, false, false, false, false, false, on);
    }

    @Test
    void usesTheOriginalMatcherByDefault() {
        when(context.getBean("caseInsensitiveTaskTextMatcher", TaskTextMatcher.class)).thenReturn(original);
        when(original.matches(task, "docs")).thenReturn(true);

        assertThat(new SwitchingTaskTextMatcher(flag(false), context).matches(task, "docs")).isTrue();
        verify(original).matches(task, "docs");
    }

    @Test
    void usesTheV2MatcherWhenFlagged() {
        when(context.getBean("foldingTaskTextMatcherV2", TaskTextMatcher.class)).thenReturn(v2);
        when(v2.matches(task, "docs")).thenReturn(false);

        assertThat(new SwitchingTaskTextMatcher(flag(true), context).matches(task, "docs")).isFalse();
        verify(v2).matches(task, "docs");
    }
}
