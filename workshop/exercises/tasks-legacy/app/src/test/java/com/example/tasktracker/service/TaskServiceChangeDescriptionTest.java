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
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.event.TaskDescriptionChangedEvent;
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
class TaskServiceChangeDescriptionTest {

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
                new TaskRuleChain(List.of(new DoneTaskIsFrozenRule())),
                Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC), events);
    }

    private Task task(TaskStatus status, String description) {
        Task task = new Task();
        task.setId(1L);
        task.setTitle("title");
        task.setDescription(description);
        task.setStatus(status);
        task.setCreatedAt(Instant.parse("2026-01-02T03:04:05Z"));
        return task;
    }

    @Test
    void changeDescriptionStoresTextAndPublishesEvent() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.TODO, null)));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        TaskView view = service.changeDescription(1L, "details");
        assertThat(view.description()).isEqualTo("details");
        assertThat(view.title()).isEqualTo("title");
        ArgumentCaptor<TaskDescriptionChangedEvent> captor = ArgumentCaptor.forClass(TaskDescriptionChangedEvent.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue().hadDescription()).isFalse();
        assertThat(captor.getValue().hasDescription()).isTrue();
    }

    @Test
    void emptyDescriptionClears() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.TODO, "old")));
        when(taskRepository.saveAndFlush(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.changeDescription(1L, "").description()).isNull();
    }

    @Test
    void doneTaskIsRejected() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task(TaskStatus.DONE, "old")));
        assertThatThrownBy(() -> service.changeDescription(1L, "new")).isInstanceOf(TaskAlreadyDoneException.class);
        verify(taskRepository, never()).saveAndFlush(any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void tooLongDescriptionIsRejectedBeforeAnyLookup() {
        assertThatThrownBy(() -> service.changeDescription(1L, "x".repeat(2001)))
                .isInstanceOf(ValidationFailedException.class);
        verifyNoInteractions(taskRepository, events);
    }

    @Test
    void unknownTaskIsNotFound() {
        when(taskRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.changeDescription(9L, "new")).isInstanceOf(NotFoundException.class);
    }
}