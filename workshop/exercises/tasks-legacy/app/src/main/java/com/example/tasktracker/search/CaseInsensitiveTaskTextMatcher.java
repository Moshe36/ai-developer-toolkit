package com.example.tasktracker.search;

import java.util.Locale;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.Task;

@Component(Constants.BeanNames.TASK_TEXT_MATCHER)
public class CaseInsensitiveTaskTextMatcher implements TaskTextMatcher {

    @Override
    public boolean matches(Task task, String searchText) {
        if (searchText == null || searchText.isBlank()) {
            return true;
        }
        String needle = searchText.toLowerCase(Locale.ROOT);
        return contains(task.getTitle(), needle) || contains(task.getDescription(), needle);
    }

    private static boolean contains(String value, String lowerCaseNeedle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerCaseNeedle);
    }
}
