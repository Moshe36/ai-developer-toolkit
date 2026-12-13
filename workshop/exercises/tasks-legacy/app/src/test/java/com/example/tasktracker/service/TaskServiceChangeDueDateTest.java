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
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.event.TaskDueDateChangedEvent;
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
class TaskServiceChangeDueDateTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final Instant LATER = Instant.parse("2026-02-03T04:05:06Z");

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
                Clock.fixed(NOW, ZoneOffset.UTC), events);
    }

    private Task task(TaskStatus status, Instant dueDate) {
        Task task = new Task();
        task.setId(1L);
        task.setTitle("t");
        task.setStatus(status);
        task.setDueDate(dueDate);
        task.setCreatedAt(NOW);
        return task;
    }

    @Test
    void changeDueDateStoresItAndPublishesEvent() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.TODO, NOW.plusSeconds(10))));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        TaskView view = service.changeDueDate(1L, LATER);
        assertThat(view.dueDate()).isEqualTo(LATER);
        ArgumentCaptor<TaskDueDateChangedEvent> captor = ArgumentCaptor.forClass(TaskDueDateChangedEvent.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue().previousDueDate()).isEqualTo(NOW.plusSeconds(10));
        assertThat(captor.getValue().newDueDate()).isEqualTo(LATER);
    }

    @Test
    void removeDueDateClearsIt() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.TODO, LATER)));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.removeDueDate(1L).dueDate()).isNull();
    }

    @Test
    void removingAbsentDueDateChangesNothing() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.TODO, null)));
        assertThat(service.removeDueDate(1L).dueDate()).isNull();
        verify(taskRepository, never()).saveAndFlush(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void doneTaskIsFrozen() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.DONE, LATER)));
        assertThatThrownBy(() -> service.changeDueDate(1L, NOW.plusSeconds(5)))
                .isInstanceOf(TaskAlreadyDoneException.class);
        assertThatThrownBy(() -> service.removeDueDate(1L)).isInstanceOf(TaskAlreadyDoneException.class);
        verify(taskRepository, never()).saveAndFlush(any());
    }

    @Test
    void pastDateIsRejectedBeforeAnyLookup() {
        assertThatThrownBy(() -> service.changeDueDate(1L, NOW.minusMillis(1)))
                .isInstanceOf(ValidationFailedException.class)
                .extracting(e -> ((ValidationFailedException) e).getField()).isEqualTo("dueDate");
        verifyNoInteractions(taskRepository, events);
    }

    @Test
    void unknownTaskIsNotFound() {
        when(taskRepository.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.changeDueDate(1L, LATER)).isInstanceOf(NotFoundException.class);
    }
}
