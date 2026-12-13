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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.event.TaskPriorityChangedEvent;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.exception.TaskAlreadyDoneException;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.mapper.MemberMapper;
import com.example.tasktracker.mapper.TaskMapper;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.rules.DoneTaskIsFrozenRule;
import com.example.tasktracker.rules.TaskRuleChain;
import com.example.tasktracker.web.dto.TaskView;

@ExtendWith(MockitoExtension.class)
class TaskServiceChangePriorityTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private MemberService memberService;
    @Mock
    private ApplicationEventPublisher events;

    private TaskServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TaskServiceImpl(taskRepository, memberService, new TaskMapper(new MemberMapper()),
                new TaskRuleChain(List.of(new DoneTaskIsFrozenRule())), CLOCK, events);
    }

    private Task task(TaskStatus status, TaskPriority priority) {
        Task task = new Task();
        task.setId(1L);
        task.setTitle("t");
        task.setStatus(status);
        task.setPriority(priority);
        task.setCreatedAt(Instant.parse("2026-01-02T03:04:05Z"));
        return task;
    }

    @Test
    void changePriorityStoresItAndPublishesEvent() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.TODO, TaskPriority.MEDIUM)));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        TaskView view = service.changePriority(1L, TaskPriority.HIGH);
        assertThat(view.priority()).isEqualTo(TaskPriority.HIGH);
        ArgumentCaptor<TaskPriorityChangedEvent> captor = ArgumentCaptor.forClass(TaskPriorityChangedEvent.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue().previous()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(captor.getValue().current()).isEqualTo(TaskPriority.HIGH);
    }

    @Test
    void taskStoredWithoutPriorityCountsAsMedium() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.TODO, null)));
        assertThat(service.get(1L).priority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(service.changePriority(1L, TaskPriority.MEDIUM).priority()).isEqualTo(TaskPriority.MEDIUM);
        verify(taskRepository, never()).saveAndFlush(any());
        verifyNoInteractions(events);
    }

    @Test
    void doneTaskIsFrozen() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.DONE, TaskPriority.LOW)));
        assertThatThrownBy(() -> service.changePriority(1L, TaskPriority.HIGH))
                .isInstanceOf(TaskAlreadyDoneException.class);
        verify(taskRepository, never()).saveAndFlush(any());
    }

    @Test
    void nullPriorityIsRejectedBeforeAnyLookup() {
        assertThatThrownBy(() -> service.changePriority(1L, null))
                .isInstanceOf(ValidationFailedException.class)
                .extracting(e -> ((ValidationFailedException) e).getField()).isEqualTo("priority");
        verifyNoInteractions(taskRepository, events);
    }

    @Test
    void unknownTaskIsNotFound() {
        when(taskRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.changePriority(9L, TaskPriority.LOW)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void createWithoutPriorityDefaultsToMediumAndKeepsGivenOne() {
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.create("a").priority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(service.create("b", null, null, TaskPriority.LOW).priority()).isEqualTo(TaskPriority.LOW);
    }
}
