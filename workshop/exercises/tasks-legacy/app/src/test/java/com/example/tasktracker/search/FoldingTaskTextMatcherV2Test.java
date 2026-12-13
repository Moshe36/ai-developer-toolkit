package com.example.tasktracker.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.Task;

class FoldingTaskTextMatcherV2Test {

    private final TaskTextMatcher v2 = new FoldingTaskTextMatcherV2();
    private final TaskTextMatcher original = new CaseInsensitiveTaskTextMatcher();

    private static Task task(String title, String description) {
        Task task = new Task();
        task.setTitle(title);
        task.setDescription(description);
        return task;
    }

    @Test
    void agreesWithTheOriginalMatcherOnTheSameInputs() {
        Task[] tasks = { task("Write Docs", null), task("Plan", "Update the SITE"), task("Plan", "Update") };
        String[] searches = { "docs", "site", "DOCS", "zzz", "", "  ", null, "100%", "_" };
        for (Task task : tasks) {
            for (String search : searches) {
                assertThat(v2.matches(task, search)).as("%s / %s", task.getTitle(), search)
                        .isEqualTo(original.matches(task, search));
            }
        }
    }

    @Test
    void matchesTitleAndDescriptionIgnoringCase() {
        assertThat(v2.matches(task("Write Docs", null), "dOcS")).isTrue();
        assertThat(v2.matches(task("Plan", "Update the Site"), "SITE")).isTrue();
        assertThat(v2.matches(task("Plan", "Update"), "docs")).isFalse();
    }
}
