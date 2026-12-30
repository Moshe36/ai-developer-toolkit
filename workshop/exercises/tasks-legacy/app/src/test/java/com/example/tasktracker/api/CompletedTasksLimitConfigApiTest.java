package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.reports.max-range-days=7")
class CompletedTasksLimitConfigApiTest extends AbstractApiTest {

    @Test
    void configuredLimitIsAcceptedUpToItsLastDay() throws Exception {
        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-07").andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(7));
    }

    @Test
    void configuredLimitRejectsOneDayMore() throws Exception {
        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-08").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "end"))
                .andExpect(jsonPath("$.message").value("The range must not exceed 7 days."));
    }
}
