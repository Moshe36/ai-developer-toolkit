package com.example.tasktracker.web;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.EnumMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.mapper.TaskCountsQueryMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.TaskCountsQuery;
import com.example.tasktracker.web.dto.TaskCountsView;

@ExtendWith(MockitoExtension.class)
class TaskCountsControllerMockitoTest {

    @Mock
    private Processor<TaskCountsQuery, TaskCountsView> countsProcessor;
    @Mock
    private TaskCountsQueryMapper queryMapper;

    private MockMvc mvc;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        TaskTrackerController controller = new TaskTrackerController(
                null, null, mock(Processor.class), null, mock(Processor.class), null, mock(Processor.class), null,
                null, null, mock(Processor.class), null, null, null, countsProcessor, queryMapper, null);
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private TaskCountsView view() {
        EnumMap<TaskStatus, Long> counts = new EnumMap<>(TaskStatus.class);
        counts.put(TaskStatus.TODO, 3L);
        counts.put(TaskStatus.IN_PROGRESS, 1L);
        counts.put(TaskStatus.DONE, 0L);
        return new TaskCountsView(counts, 2, 1);
    }

    @Test
    void withoutParameterMapsNullAssigneeAndReturnsTheReportShape() throws Exception {
        TaskCountsQuery query = new TaskCountsQuery(null);
        when(queryMapper.toQuery(null)).thenReturn(query);
        when(countsProcessor.process(query)).thenReturn(view());

        mvc.perform(get("/reports/task-counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byStatus.TODO").value(3))
                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1))
                .andExpect(jsonPath("$.byStatus.DONE").value(0))
                .andExpect(jsonPath("$.unassigned").value(2))
                .andExpect(jsonPath("$.overdue").value(1));
    }

    @Test
    void assigneeIdIsPassedThroughTheMapperToTheProcessor() throws Exception {
        TaskCountsQuery query = new TaskCountsQuery(4L);
        when(queryMapper.toQuery(4L)).thenReturn(query);
        when(countsProcessor.process(query)).thenReturn(view());

        mvc.perform(get("/reports/task-counts").param("assigneeId", "4")).andExpect(status().isOk());

        verify(queryMapper).toQuery(4L);
        verify(countsProcessor).process(query);
    }

    @Test
    void nonNumericAssigneeIdIsRejectedBeforeAnyProcessing() throws Exception {
        mvc.perform(get("/reports/task-counts").param("assigneeId", "abc")).andExpect(status().isBadRequest());

        verifyNoInteractions(queryMapper, countsProcessor);
    }
}
