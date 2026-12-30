package com.example.tasktracker.service;

import java.time.Instant;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.web.dto.MemberOverdueView;
import com.example.tasktracker.web.dto.OverdueByMemberView;

@ExtendWith(MockitoExtension.class)
public abstract class AbstractOverdueByMemberMockitoTest {

    protected static final Instant LATE = Instant.parse("2026-12-02T10:00:00Z");

    protected Member member(long id, String name) {
        Member member = new Member();
        member.setId(id);
        member.setName(name);
        return member;
    }

    protected Task task(TaskStatus status, Instant due, Member assignee) {
        Task task = new Task();
        task.setStatus(status);
        task.setDueDate(due);
        task.setAssignee(assignee);
        return task;
    }

    protected OverdueByMemberView viewOf(long unassigned, MemberOverdueView... rows) {
        return new OverdueByMemberView(java.util.List.of(rows), unassigned);
    }
}
