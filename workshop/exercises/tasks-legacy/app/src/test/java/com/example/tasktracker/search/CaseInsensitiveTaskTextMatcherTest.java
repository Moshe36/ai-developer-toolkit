package com.example.tasktracker.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.Task;

class CaseInsensitiveTaskTextMatcherTest {

    private final TaskTextMatcher matcher = new CaseInsensitiveTaskTextMatcher();

    private static Task task(String title, String description) {
        Task task = new Task();
        task.setTitle(title);
        task.setDescription(description);
        return task;
    }

    @Test
    void matchesTitleIgnoringCase() {
        assertThat(matcher.matches(task("Write Docs", null), "dOcS")).isTrue();
    }

    @Test
    void matchesDescriptionIgnoringCase() {
        assertThat(matcher.matches(task("Plan", "Update the Site"), "SITE")).isTrue();
    }

    @Test
    void doesNotMatchOtherText() {
        assertThat(matcher.matches(task("Plan", "Update"), "docs")).isFalse();
    }

    @Test
    void nullOrBlankSearchMatchesEverything() {
        assertThat(matcher.matches(task("Plan", null), null)).isTrue();
        assertThat(matcher.matches(task("Plan", null), "  ")).isTrue();
    }
}
