package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.config.RuleProperties;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.event.TaskUnassignedEvent;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.exception.TaskAlreadyDoneException;
import com.example.tasktracker.exception.TaskInProgressException;
import com.example.tasktracker.mapper.MemberMapper;
import com.example.tasktracker.mapper.TaskMapper;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.rules.AssigneeRequiredRule;
import com.example.tasktracker.rules.DoneTaskIsFrozenRule;
import com.example.tasktracker.rules.InProgressRequiresOwnerRule;
import com.example.tasktracker.rules.TaskRuleChain;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskServiceUnassignTest {

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private MemberService memberService;
    @Mock
    private ApplicationEventPublisher events;

    private TaskServiceImpl service;

    @BeforeEach
    void setUp() {
        TaskRuleChain chain = new TaskRuleChain(List.of(new DoneTaskIsFrozenRule(),
                new AssigneeRequiredRule(new RuleProperties(Set.of(TaskStatus.IN_PROGRESS, TaskStatus.DONE))),
                new InProgressRequiresOwnerRule()));
        service = new TaskServiceImpl(taskRepository, memberService, new TaskMapper(new MemberMapper()), chain,
                Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC), events);
    }

    private Task task(TaskStatus status, Member assignee) {
        Task task = new Task();
        task.setId(1L);
        task.setTitle("t");
        task.setStatus(status);
        task.setAssignee(assignee);
        task.setCreatedAt(Instant.parse("2026-01-02T03:04:05Z"));
        return task;
    }

    private Member member() {
        Member member = new Member();
        member.setId(5L);
        member.setName("Ada");
        member.setEmail("ada@example.com");
        return member;
    }

    @Test
    void unassignClearsAssigneeAndPublishesEvent() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.TODO, member())));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        TaskView view = service.unassign(1L);
        assertThat(view.assignee()).isNull();
        ArgumentCaptor<TaskUnassignedEvent> captor = ArgumentCaptor.forClass(TaskUnassignedEvent.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue().previousAssigneeId()).isEqualTo(5L);
    }

    @Test
    void unassignWithoutAssigneeChangesNothing() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.TODO, null)));
        TaskView view = service.unassign(1L);
        assertThat(view.assignee()).isNull();
        verify(taskRepository, never()).saveAndFlush(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void unassignInProgressIsRejected() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.IN_PROGRESS, member())));
        assertThatThrownBy(() -> service.unassign(1L)).isInstanceOf(TaskInProgressException.class);
        verify(taskRepository, never()).saveAndFlush(any());
    }

    @Test
    void unassignDoneIsRejected() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.DONE, member())));
        assertThatThrownBy(() -> service.unassign(1L)).isInstanceOf(TaskAlreadyDoneException.class);
        verify(taskRepository, never()).saveAndFlush(any());
    }

    @Test
    void unassignUnknownTaskIsNotFound() {
        when(taskRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.unassign(9L)).isInstanceOf(NotFoundException.class);
    }
}
