package com.example.tasktracker.wip;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

class WipLimitRuleTest {

    private MemberWipLimitResolver limits;
    private InProgressCounter counter;
    private MemberCapacityLock lock;
    private WipLimitRule rule;

    @BeforeEach
    void setUp() {
        limits = mock(MemberWipLimitResolver.class);
        when(limits.limitOf(anyLong())).thenReturn(5);
        counter = mock(InProgressCounter.class);
        lock = mock(MemberCapacityLock.class);
        rule = new WipLimitRule(limits, counter, lock);
    }

    private Task task(TaskStatus status, Long memberId) {
        Task task = new Task();
        task.setId(10L);
        task.setStatus(status);
        if (memberId != null) {
            Member member = new Member();
            member.setId(memberId);
            task.setAssignee(member);
        }
        return task;
    }

    @Test
    void refusesWhenMemberIsAtTheLimit() {
        when(counter.countInProgress(7L)).thenReturn(5L);
        WipLimitReachedException e = assertThrows(WipLimitReachedException.class,
                () -> rule.checkStatusChange(task(TaskStatus.TODO, 7L), TaskStatus.IN_PROGRESS));
        assertEquals(Constants.ErrorCodes.WIP_LIMIT_REACHED, e.getCode());
        verify(lock).acquire(7L);
    }

    @Test
    void allowsBelowTheLimit() {
        when(counter.countInProgress(7L)).thenReturn(4L);
        assertDoesNotThrow(() -> rule.checkStatusChange(task(TaskStatus.TODO, 7L), TaskStatus.IN_PROGRESS));
    }

    @Test
    void ignoresOtherTargetsAndUnassignedTasks() {
        rule.checkStatusChange(task(TaskStatus.TODO, 7L), TaskStatus.DONE);
        rule.checkStatusChange(task(TaskStatus.IN_PROGRESS, 7L), TaskStatus.TODO);
        rule.checkStatusChange(task(TaskStatus.TODO, null), TaskStatus.IN_PROGRESS);
        rule.checkStatusChange(task(TaskStatus.IN_PROGRESS, 7L), TaskStatus.IN_PROGRESS);
        verify(counter, never()).countInProgress(7L);
    }

    private Member member(Long id) {
        Member member = new Member();
        member.setId(id);
        return member;
    }

    @Test
    void refusesReassigningInProgressTaskToMemberAtTheLimit() {
        when(counter.countInProgress(8L)).thenReturn(5L);
        assertThrows(WipLimitReachedException.class,
                () -> rule.checkReassignment(task(TaskStatus.IN_PROGRESS, 7L), member(8L)));
        verify(lock).acquire(8L);
    }

    @Test
    void allowsReassigningInProgressTaskBelowTheLimit() {
        when(counter.countInProgress(8L)).thenReturn(4L);
        assertDoesNotThrow(() -> rule.checkReassignment(task(TaskStatus.IN_PROGRESS, 7L), member(8L)));
    }

    @Test
    void ignoresReassigningTasksThatAreNotInProgressOrStayWithTheirOwner() {
        rule.checkReassignment(task(TaskStatus.TODO, 7L), member(8L));
        rule.checkReassignment(task(TaskStatus.IN_PROGRESS, 7L), member(7L));
        verify(counter, never()).countInProgress(8L);
        verify(counter, never()).countInProgress(7L);
    }

    @Test
    void usesTheLimitOfTheMemberReceivingTheTask() {
        when(limits.limitOf(7L)).thenReturn(2);
        when(counter.countInProgress(7L)).thenReturn(2L);
        WipLimitReachedException e = assertThrows(WipLimitReachedException.class,
                () -> rule.checkStatusChange(task(TaskStatus.TODO, 7L), TaskStatus.IN_PROGRESS));
        assertEquals("Member 7 already has 2 tasks in progress.", e.getMessage());
    }

    @Test
    void memberAboveALoweredLimitIsRefusedAndMemberWithHigherLimitIsNot() {
        when(limits.limitOf(7L)).thenReturn(1);
        when(counter.countInProgress(7L)).thenReturn(3L);
        assertThrows(WipLimitReachedException.class,
                () -> rule.checkStatusChange(task(TaskStatus.TODO, 7L), TaskStatus.IN_PROGRESS));
        when(limits.limitOf(8L)).thenReturn(20);
        when(counter.countInProgress(8L)).thenReturn(19L);
        assertDoesNotThrow(() -> rule.checkReassignment(task(TaskStatus.IN_PROGRESS, 7L), member(8L)));
    }
}