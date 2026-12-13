package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Spy;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.MemberOverdue;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.mapper.OverdueByMemberMapper;
import com.example.tasktracker.rules.OverduePolicy;
import com.example.tasktracker.web.dto.MemberOverdueView;
import com.example.tasktracker.web.dto.OverdueByMemberView;

class OverdueByMemberCalculatorTest extends AbstractOverdueByMemberMockitoTest {

    @Mock
    private OverduePolicy overduePolicy;
    @Spy
    private OverdueByMemberMapper mapper = new OverdueByMemberMapper();

    private OverdueByMemberCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new OverdueByMemberCalculator(overduePolicy, mapper);
        lenient().when(overduePolicy.isOverdue(any(Task.class)))
                .thenAnswer(invocation -> ((Task) invocation.getArgument(0)).getDueDate() == LATE
                        && ((Task) invocation.getArgument(0)).getStatus() != TaskStatus.DONE);
    }

    @Test
    void membersWithoutTasksGetZeroAndNoUnassigned() {
        assertThat(calculator.calculate(List.of(member(1, "Ada")), List.of()))
                .isEqualTo(viewOf(0, new MemberOverdueView(1L, "Ada", 0)));
    }

    @Test
    void onlyTasksTheMockedPolicyCallsOverdueCountAndUnassignedAreSeparate() {
        Member ada = member(1, "Ada");
        Task onTime = task(TaskStatus.TODO, null, ada);
        List<Task> tasks = List.of(task(TaskStatus.TODO, LATE, ada), task(TaskStatus.DONE, LATE, ada), onTime,
                task(TaskStatus.IN_PROGRESS, LATE, null), task(TaskStatus.TODO, LATE, null));

        OverdueByMemberView view = calculator.calculate(List.of(ada), tasks);

        assertThat(view.members()).containsExactly(new MemberOverdueView(1L, "Ada", 1));
        assertThat(view.unassignedOverdue()).isEqualTo(2);
        verify(overduePolicy).isOverdue(onTime);
        verify(mapper).toView(any(), org.mockito.ArgumentMatchers.eq(2L));
    }

    @Test
    void ordersByOverdueDescendingThenNameIgnoringCaseThenId() {
        List<MemberOverdue> rows = calculator.calculateRows(
                List.of(member(4, "zed"), member(3, "bea"), member(2, "Bea"), member(1, "Cy")),
                Map.of(1L, 1L));
        assertThat(rows).extracting(MemberOverdue::getMemberId).containsExactly(1L, 2L, 3L, 4L);
        assertThat(rows.get(0).getOverdue()).isEqualTo(1L);
    }
}
