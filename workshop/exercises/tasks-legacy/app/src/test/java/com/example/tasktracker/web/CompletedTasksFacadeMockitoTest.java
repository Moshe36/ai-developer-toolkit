package com.example.tasktracker.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.mapper.CompletedTasksQueryMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.CompletedTasksQuery;
import com.example.tasktracker.web.dto.CompletedTasksView;

@ExtendWith(MockitoExtension.class)
class CompletedTasksFacadeMockitoTest {

    @Mock
    private Processor<CompletedTasksQuery, CompletedTasksView> processor;
    @Mock
    private CompletedTasksQueryMapper queryMapper;

    @Test
    void parametersGoThroughTheMapperToTheProcessor() {
        CompletedTasksQuery query = new CompletedTasksQuery(LocalDate.parse("2026-03-01"),
                LocalDate.parse("2026-03-02"), 4L);
        CompletedTasksView view = new CompletedTasksView(query.start(), query.end(), 0, List.of());
        when(queryMapper.toQuery("2026-03-01", "2026-03-02", 4L)).thenReturn(query);
        when(processor.process(query)).thenReturn(view);

        assertThat(new CompletedTasksFacade(processor, queryMapper).completedTasks("2026-03-01", "2026-03-02", 4L))
                .isSameAs(view);

        verify(queryMapper).toQuery("2026-03-01", "2026-03-02", 4L);
    }
}
