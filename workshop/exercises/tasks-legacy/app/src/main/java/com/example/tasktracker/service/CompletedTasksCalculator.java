package com.example.tasktracker.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.CompletedDayCount;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.mapper.CompletedTasksMapper;
import com.example.tasktracker.web.dto.CompletedTasksView;

@Component
public class CompletedTasksCalculator {

    private final CompletedTasksMapper mapper;
    private final CompletionDayResolver dayResolver;

    public CompletedTasksCalculator(CompletedTasksMapper mapper, CompletionDayResolver dayResolver) {
        this.mapper = mapper;
        this.dayResolver = dayResolver;
    }

    public CompletedTasksView calculate(CompletedTasksQuery query, List<Task> tasks) {
        return mapper.toView(query, calculateRows(query.start(), query.end(), tasks));
    }

    public List<CompletedDayCount> calculateRows(LocalDate start, LocalDate end, List<Task> tasks) {
        Map<LocalDate, Long> perDay = new LinkedHashMap<>();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            perDay.put(day, 0L);
        }
        for (Task task : tasks) {
            LocalDate day = dayResolver.resolve(task);
            if (day == null) {
                continue;
            }
            perDay.computeIfPresent(day, (key, count) -> count + 1);
        }
        List<CompletedDayCount> rows = new ArrayList<>();
        perDay.forEach((day, count) -> {
            CompletedDayCount row = new CompletedDayCount();
            row.setDate(day);
            row.setCompleted(count);
            rows.add(row);
        });
        return rows;
    }
}
