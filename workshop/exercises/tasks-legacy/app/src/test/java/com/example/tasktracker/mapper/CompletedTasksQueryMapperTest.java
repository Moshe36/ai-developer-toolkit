package com.example.tasktracker.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.service.CompletedTasksQuery;

class CompletedTasksQueryMapperTest {

    private final CompletedTasksQueryMapper mapper = new CompletedTasksQueryMapper();

    @Test
    void datesAndMemberAreCarriedIntoTheQuery() {
        assertThat(mapper.toQuery("2026-03-01", "2026-03-05", 4L)).isEqualTo(
                new CompletedTasksQuery(LocalDate.parse("2026-03-01"), LocalDate.parse("2026-03-05"), 4L));
    }

    @Test
    void missingStartIsReportedOnStart() {
        assertThatThrownBy(() -> mapper.toQuery(null, "2026-03-05", null))
                .isInstanceOf(InvalidParameterException.class)
                .extracting("field").isEqualTo("start");
    }

    @Test
    void blankEndIsReportedOnEnd() {
        assertThatThrownBy(() -> mapper.toQuery("2026-03-05", " ", null))
                .isInstanceOf(InvalidParameterException.class)
                .extracting("field").isEqualTo("end");
    }

    @Test
    void malformedDateIsReportedOnItsField() {
        assertThatThrownBy(() -> mapper.toQuery("2026-03-05", "05/03/2026", null))
                .isInstanceOf(InvalidParameterException.class)
                .extracting("field").isEqualTo("end");
    }
}
