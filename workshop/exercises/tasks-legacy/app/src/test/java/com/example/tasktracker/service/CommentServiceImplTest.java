package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.config.CommentProperties;
import com.example.tasktracker.domain.Comment;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.event.CommentAddedEvent;
import com.example.tasktracker.event.CommentsListedEvent;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.mapper.CommentMapper;
import com.example.tasktracker.mapper.MemberMapper;
import com.example.tasktracker.repository.CommentRepository;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.web.dto.CommentView;

class CommentServiceImplTest {

    private final CommentRepository commentRepository = mock(CommentRepository.class);
    private final TaskRepository taskRepository = mock(TaskRepository.class);
    private final MemberService memberService = mock(MemberService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);

    private CommentServiceImpl service;
    private Task task;
    private Member author;

    @BeforeEach
    void setUp() {
        service = new CommentServiceImpl(commentRepository, taskRepository, memberService,
                new CommentMapper(new MemberMapper()), new CommentValidator(new CommentProperties(null)),
                Clock.fixed(Instant.parse("2026-01-02T03:04:05.678901Z"), ZoneOffset.UTC), events);
        task = new Task();
        task.setId(1L);
        task.setStatus(TaskStatus.DONE);
        author = new Member();
        author.setId(5L);
        author.setName("Ada");
        author.setEmail("ada@example.com");
        when(commentRepository.saveAndFlush(any(Comment.class))).thenAnswer(call -> {
            Comment saved = call.getArgument(0);
            saved.setId(11L);
            return saved;
        });
    }

    @Test
    void addStoresCommentWithMillisecondClockTimeAndPublishesEvent() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(memberService.requireMember(5L, "authorId")).thenReturn(author);

        CommentView view = service.add(new CommentCreateCommand(1L, 5L, "Hello"));

        assertThat(view.id()).isEqualTo(11L);
        assertThat(view.taskId()).isEqualTo(1L);
        assertThat(view.author().name()).isEqualTo("Ada");
        assertThat(view.text()).isEqualTo("Hello");
        assertThat(view.createdAt()).isEqualTo(Instant.parse("2026-01-02T03:04:05.678Z"));
        ArgumentCaptor<CommentAddedEvent> event = ArgumentCaptor.forClass(CommentAddedEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue()).isEqualTo(new CommentAddedEvent(11L, 1L, 5L));
        assertThat(task.getStatus()).isEqualTo(TaskStatus.DONE);
        verify(taskRepository, never()).save(any());
    }

    @Test
    void unknownTaskIsNotFoundWithoutField() {
        when(taskRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(new CommentCreateCommand(1L, 5L, "Hello")))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getField()).isNull());
        verifyNoInteractions(events);
    }

    @Test
    void unknownAuthorIsNotFoundOnAuthorId() {
        when(taskRepository.findById(1L)).thenReturn(Optional.of(task));
        when(memberService.requireMember(5L, "authorId"))
                .thenThrow(new NotFoundException("Member", 5L, "authorId"));

        assertThatThrownBy(() -> service.add(new CommentCreateCommand(1L, 5L, "Hello")))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getField()).isEqualTo("authorId"));
        verify(commentRepository, never()).saveAndFlush(any());
        verifyNoInteractions(events);
    }

    @Test
    void listMapsCommentsInRepositoryOrderAndPublishesEvent() {
        Comment first = new Comment();
        first.setId(1L);
        first.setTask(task);
        first.setAuthor(author);
        first.setText("one");
        first.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        Comment second = new Comment();
        second.setId(2L);
        second.setTask(task);
        second.setAuthor(author);
        second.setText("two");
        second.setCreatedAt(Instant.parse("2026-01-02T00:00:00Z"));
        when(taskRepository.existsById(1L)).thenReturn(true);
        when(commentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(1L)).thenReturn(List.of(first, second));

        List<CommentView> views = service.list(new CommentListQuery(1L));

        assertThat(views).extracting(CommentView::text).containsExactly("one", "two");
        verify(events).publishEvent(new CommentsListedEvent(1L, 2));
    }

    @Test
    void listOfUnknownTaskIsNotFound() {
        when(taskRepository.existsById(1L)).thenReturn(false);

        assertThatThrownBy(() -> service.list(new CommentListQuery(1L)))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getField()).isNull());
        verify(commentRepository, never()).findByTaskIdOrderByCreatedAtAscIdAsc(any());
        verifyNoInteractions(events);
    }

    @Test
    void invalidTextIsRejectedBeforeAnyLookup() {
        assertThatThrownBy(() -> service.add(new CommentCreateCommand(1L, 5L, " ")))
                .isInstanceOf(ValidationFailedException.class);
        verifyNoInteractions(taskRepository, memberService, events);
    }
}
