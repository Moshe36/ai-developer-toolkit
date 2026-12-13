package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import com.example.tasktracker.event.TaskTitleChangedEvent;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.exception.TaskAlreadyDoneException;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.mapper.MemberMapper;
import com.example.tasktracker.mapper.TaskMapper;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.rules.AssigneeRequiredRule;
import com.example.tasktracker.rules.DoneTaskIsFrozenRule;
import com.example.tasktracker.rules.InProgressRequiresOwnerRule;
import com.example.tasktracker.rules.TaskRuleChain;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskServiceChangeTitleTest {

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

    private Task task(TaskStatus status) {
        Member member = new Member();
        member.setId(5L);
        member.setName("Ada");
        member.setEmail("ada@example.com");
        Task task = new Task();
        task.setId(1L);
        task.setTitle("old");
        task.setStatus(status);
        task.setAssignee(member);
        task.setCreatedAt(Instant.parse("2026-01-02T03:04:05Z"));
        return task;
    }

    @Test
    void changeTitleKeepsStatusAndAssigneeAndPublishesEvent() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.IN_PROGRESS)));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        TaskView view = service.changeTitle(1L, "new");
        assertThat(view.title()).isEqualTo("new");
        assertThat(view.status()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(view.assignee().id()).isEqualTo(5L);
        ArgumentCaptor<TaskTitleChangedEvent> captor = ArgumentCaptor.forClass(TaskTitleChangedEvent.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue().previousTitle()).isEqualTo("old");
        assertThat(captor.getValue().newTitle()).isEqualTo("new");
    }

    @Test
    void changeTitleOfDoneTaskIsRejected() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.DONE)));
        assertThatThrownBy(() -> service.changeTitle(1L, "new")).isInstanceOf(TaskAlreadyDoneException.class);
        verify(taskRepository, never()).saveAndFlush(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void changeTitleWithBlankTitleIsRejectedBeforeAnyLookup() {
        assertThatThrownBy(() -> service.changeTitle(1L, "  "))
                .isInstanceOf(ValidationFailedException.class)
                .hasMessage("Field 'title' must not be blank.")
                .extracting(e -> ((ValidationFailedException) e).getField()).isEqualTo("title");
        assertThatThrownBy(() -> service.changeTitle(1L, null)).isInstanceOf(ValidationFailedException.class);
        verifyNoInteractions(taskRepository, events);
    }

    @Test
    void changeTitleOfUnknownTaskIsNotFound() {
        when(taskRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.changeTitle(9L, "new")).isInstanceOf(NotFoundException.class);
    }
}
