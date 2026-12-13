package com.example.tasktracker.mapper;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.CompletedDayCount;
import com.example.tasktracker.service.CompletedTasksQuery;
import com.example.tasktracker.web.dto.CompletedDayView;
import com.example.tasktracker.web.dto.CompletedTasksView;

@Component
public class CompletedTasksMapper {

    public CompletedDayView toDayView(CompletedDayCount row) {
        if (row == null) {
            return null;
        }
        return new CompletedDayView(row.getDate(), row.getCompleted());
    }

    public CompletedTasksView toView(CompletedTasksQuery query, List<CompletedDayCount> rows) {
        List<CompletedDayView> days = rows.stream().map(this::toDayView).toList();
        long total = rows.stream().mapToLong(CompletedDayCount::getCompleted).sum();
        return new CompletedTasksView(query.start(), query.end(), total, days);
    }
}
