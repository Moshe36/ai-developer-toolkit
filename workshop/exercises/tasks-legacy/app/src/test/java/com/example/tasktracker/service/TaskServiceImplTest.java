package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.data.domain.Sort;

import com.example.tasktracker.config.RuleProperties;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.event.TaskStatusChangedEvent;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.exception.TaskAlreadyDoneException;
import com.example.tasktracker.exception.TaskNotAssignedException;
import com.example.tasktracker.mapper.MemberMapper;
import com.example.tasktracker.mapper.TaskMapper;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.rules.AssigneeRequiredRule;
import com.example.tasktracker.rules.DoneTaskIsFrozenRule;
import com.example.tasktracker.rules.TaskRuleChain;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05.678Z");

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
                new AssigneeRequiredRule(new RuleProperties(Set.of(TaskStatus.IN_PROGRESS, TaskStatus.DONE)))));
        service = new TaskServiceImpl(taskRepository, memberService, new TaskMapper(new MemberMapper()), chain,
                Clock.fixed(NOW, ZoneOffset.UTC), events);
    }

    private Task task(long id, TaskStatus status, Member assignee) {
        Task task = new Task();
        task.setId(id);
        task.setTitle("t");
        task.setStatus(status);
        task.setAssignee(assignee);
        task.setCreatedAt(NOW);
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
    void createUsesClockAndStartsAsTodo() {
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        TaskView view = service.create("Docs");
        assertThat(view.status()).isEqualTo(TaskStatus.TODO);
        assertThat(view.assignee()).isNull();
        assertThat(view.createdAt()).isEqualTo(NOW);
    }

    @Test
    void listWithStatusUsesStatusQuery() {
        when(taskRepository.findByStatus(eq(TaskStatus.DONE), any(Sort.class)))
                .thenReturn(List.of(task(2, TaskStatus.DONE, member())));
        assertThat(service.list(TaskStatus.DONE)).extracting(TaskView::id).containsExactly(2L);
        verify(taskRepository, never()).findAll(any(Sort.class));
    }

    @Test
    void listWithoutStatusReturnsAll() {
        when(taskRepository.findAll(any(Sort.class))).thenReturn(List.of(task(1, TaskStatus.TODO, null)));
        assertThat(service.list(null)).hasSize(1);
        assertThat(service.list()).hasSize(1);
        verify(taskRepository, never()).findByStatus(any(), any());
    }

    @Test
    void getUnknownTaskThrowsNotFound() {
        when(taskRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(9L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void changeStatusWithoutAssigneeIsRejectedAndNotSaved() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(1, TaskStatus.TODO, null)));
        assertThatThrownBy(() -> service.changeStatus(1L, TaskStatus.IN_PROGRESS))
                .isInstanceOf(TaskNotAssignedException.class);
        verify(taskRepository, never()).saveAndFlush(any());
    }

    @Test
    void changeStatusPublishesEvent() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(1, TaskStatus.TODO, member())));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        TaskView view = service.changeStatus(1L, TaskStatus.IN_PROGRESS);
        assertThat(view.status()).isEqualTo(TaskStatus.IN_PROGRESS);
        ArgumentCaptor<TaskStatusChangedEvent> captor = ArgumentCaptor.forClass(TaskStatusChangedEvent.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue().from()).isEqualTo(TaskStatus.TODO);
        assertThat(captor.getValue().to()).isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    void doneTaskCannotBeReassigned() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(1, TaskStatus.DONE, member())));
        assertThatThrownBy(() -> service.assign(1L, 5L)).isInstanceOf(TaskAlreadyDoneException.class);
        verify(memberService, never()).requireMember(any());
    }

    @Test
    void assignReplacesAssignee() {
        Member ada = member();
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(1, TaskStatus.TODO, null)));
        when(memberService.requireMember(5L)).thenReturn(ada);
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.assign(1L, 5L).assignee().id()).isEqualTo(5L);
    }

    @Test
    void searchByAssigneeAndStatusChecksMemberAndUsesCombinedQuery() {
        when(memberService.requireMember(5L, "assigneeId")).thenReturn(member());
        when(taskRepository.findByAssigneeIdAndStatus(eq(5L), eq(TaskStatus.DONE), any(Sort.class)))
                .thenReturn(List.of(task(3, TaskStatus.DONE, member())));
        assertThat(service.search(TaskFilter.builder().assigneeId(5L).status(TaskStatus.DONE).build()))
                .extracting(TaskView::id).containsExactly(3L);
    }

    @Test
    void searchByAssigneeOnlyUsesAssigneeQuery() {
        when(memberService.requireMember(5L, "assigneeId")).thenReturn(member());
        when(taskRepository.findByAssigneeId(eq(5L), any(Sort.class))).thenReturn(List.of());
        assertThat(service.search(TaskFilter.builder().assigneeId(5L).build())).isEmpty();
        verify(taskRepository, never()).findAll(any(Sort.class));
    }

    @Test
    void searchByUnknownAssigneeIsNotFound() {
        when(memberService.requireMember(8L, "assigneeId")).thenThrow(new NotFoundException("Member", 8L, "assigneeId"));
        assertThatThrownBy(() -> service.search(TaskFilter.builder().assigneeId(8L).build()))
                .isInstanceOf(NotFoundException.class);
        verify(taskRepository, never()).findByAssigneeId(any(), any(Sort.class));
    }

    @Test
    void searchUnassignedUsesNullAssigneeQueryWithoutMemberLookup() {
        when(taskRepository.findByAssigneeIsNull(any(Sort.class))).thenReturn(List.of(task(4, TaskStatus.TODO, null)));
        assertThat(service.search(TaskFilter.builder().unassigned(true).build()))
                .extracting(TaskView::id).containsExactly(4L);
        verify(memberService, never()).requireMember(any(), any());
    }

    @Test
    void searchUnassignedWithStatusUsesCombinedQuery() {
        when(taskRepository.findByAssigneeIsNullAndStatus(eq(TaskStatus.TODO), any(Sort.class)))
                .thenReturn(List.of(task(4, TaskStatus.TODO, null)));
        assertThat(service.search(TaskFilter.builder().unassigned(true).status(TaskStatus.TODO).build())).hasSize(1);
    }

    @Test
    void searchUnassignedWithAssigneeIsRejectedBeforeAnyLookup() {
        assertThatThrownBy(() -> service.search(TaskFilter.builder().unassigned(true).assigneeId(5L).build()))
                .isInstanceOf(InvalidParameterException.class)
                .hasFieldOrPropertyWithValue("field", "unassigned");
        verify(memberService, never()).requireMember(any(), any());
    }
    @Test
    void movingToDoneStampsCompletionTimeFromClockAndPublishesEvent() {
        Task task = task(9, TaskStatus.IN_PROGRESS, member());
        when(taskRepository.findById(9L)).thenReturn(Optional.of(task));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        TaskView view = service.changeStatus(9L, TaskStatus.DONE);
        assertThat(view.completedAt()).isEqualTo(NOW);
        verify(events).publishEvent(new com.example.tasktracker.event.TaskCompletedEvent(9L, NOW));
    }

    @Test
    void movingToOtherStatusLeavesCompletionTimeEmpty() {
        Task task = task(9, TaskStatus.TODO, member());
        when(taskRepository.findById(9L)).thenReturn(Optional.of(task));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.changeStatus(9L, TaskStatus.IN_PROGRESS).completedAt()).isNull();
        verify(events, never()).publishEvent(any(com.example.tasktracker.event.TaskCompletedEvent.class));
    }
}