package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.config.ReportProperties;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.service.CompletedTasksQuery;

class CompletedTasksRuleChainTest {

    private final CompletedTasksRuleChain chain = new CompletedTasksRuleChain(
            List.of(new CompletedTasksRangeOrderRule(), new CompletedTasksRangeLengthRule(new ReportProperties(90))));

    private CompletedTasksQuery query(String start, String end) {
        return new CompletedTasksQuery(LocalDate.parse(start), LocalDate.parse(end), null);
    }

    @Test
    void validRangeIsReturnedUnchanged() {
        CompletedTasksQuery query = query("2026-01-01", "2026-03-31");
        assertThat(chain.check(query)).isSameAs(query);
    }

    @Test
    void endBeforeStartIsRejectedOnEnd() {
        assertThatThrownBy(() -> chain.check(query("2026-03-02", "2026-03-01")))
                .isInstanceOf(InvalidParameterException.class)
                .extracting("field").isEqualTo("end");
    }

    @Test
    void rangeLongerThanTheConfiguredLimitIsRejectedOnEnd() {
        assertThatThrownBy(() -> chain.check(query("2026-01-01", "2026-04-01")))
                .isInstanceOf(InvalidParameterException.class)
                .extracting("field").isEqualTo("end");
    }
}
