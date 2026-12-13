package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.MemberWorkload;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.mapper.MemberWorkloadMapper;
import com.example.tasktracker.repository.MemberStatusCount;
import com.example.tasktracker.web.dto.MemberWorkloadView;

class MemberWorkloadCalculatorTest {

    private final MemberWorkloadCalculator calculator = new MemberWorkloadCalculator(new MemberWorkloadMapper());

    private Member member(long id, String name) {
        Member member = new Member();
        member.setId(id);
        member.setName(name);
        return member;
    }

    private MemberStatusCount count(long memberId, TaskStatus status, long total) {
        MemberStatusCount count = mock(MemberStatusCount.class);
        when(count.getMemberId()).thenReturn(memberId);
        when(count.getStatus()).thenReturn(status);
        when(count.getTotal()).thenReturn(total);
        return count;
    }

    @Test
    void membersWithoutCountsGetZeros() {
        assertThat(calculator.calculate(List.of(member(1, "Ada")), List.of()))
                .containsExactly(new MemberWorkloadView(1L, "Ada", 0, 0));
    }

    @Test
    void openCombinesTodoAndInProgressAndDoneIsSeparate() {
        List<MemberWorkloadView> report = calculator.calculate(List.of(member(1, "Ada")),
                List.of(count(1, TaskStatus.TODO, 2), count(1, TaskStatus.IN_PROGRESS, 3),
                        count(1, TaskStatus.DONE, 4)));
        assertThat(report).containsExactly(new MemberWorkloadView(1L, "Ada", 5, 4));
    }

    @Test
    void ordersByOpenDescendingThenNameIgnoringCaseThenId() {
        List<MemberWorkloadView> report = calculator.calculate(
                List.of(member(4, "zed"), member(3, "bea"), member(2, "Bea"), member(1, "Cy")),
                List.of(count(1, TaskStatus.TODO, 1)));
        assertThat(report).extracting(MemberWorkloadView::memberId).containsExactly(1L, 2L, 3L, 4L);
    }

    @Test
    void rowsKeepPlainDataInTheSameOrder() {
        List<MemberWorkload> rows = calculator.calculateRows(List.of(member(1, "Ada"), member(2, "Bob")),
                List.of(count(2, TaskStatus.DONE, 1), count(2, TaskStatus.TODO, 1)));
        assertThat(rows).extracting(MemberWorkload::getMemberId).containsExactly(2L, 1L);
        assertThat(rows.get(0).getOpen()).isEqualTo(1L);
        assertThat(rows.get(0).getDone()).isEqualTo(1L);
    }
}