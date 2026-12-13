package com.example.tasktracker.search;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.Task;

@Component(Constants.BeanNames.TASK_TEXT_MATCHER_V2)
public class FoldingTaskTextMatcherV2 implements TaskTextMatcher {

    @Override
    public boolean matches(Task task, String searchText) {
        if (searchText == null || searchText.isBlank()) {
            return true;
        }
        String needle = TextFolding.fold(searchText);
        return foldedContains(task.getTitle(), needle) || foldedContains(task.getDescription(), needle);
    }

    private static boolean foldedContains(String field, String foldedNeedle) {
        return field != null && TextFolding.fold(field).contains(foldedNeedle);
    }
}
