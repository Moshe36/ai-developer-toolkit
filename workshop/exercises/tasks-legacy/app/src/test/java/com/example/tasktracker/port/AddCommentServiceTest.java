package com.example.tasktracker.port;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.NewComment;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.mapper.NewCommentFactory;
import com.example.tasktracker.port.in.AddCommentService;
import com.example.tasktracker.port.in.ListCommentsService;
import com.example.tasktracker.port.out.CommentAuthorPort;
import com.example.tasktracker.port.out.CommentEventPort;
import com.example.tasktracker.port.out.CommentStorePort;
import com.example.tasktracker.port.out.CommentTaskPort;
import com.example.tasktracker.rules.CommentRuleChain;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.web.dto.CommentView;

class AddCommentServiceTest {

    private final CommentTaskPort tasks = mock(CommentTaskPort.class);
    private final CommentAuthorPort authors = mock(CommentAuthorPort.class);
    private final CommentStorePort store = mock(CommentStorePort.class);
    private final CommentEventPort events = mock(CommentEventPort.class);
    private final Instant now = Instant.parse("2026-12-03T08:51:59.450123Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);

    @Test
    void savesTruncatedDraftAndPublishesEvent() {
        CommentView view = new CommentView(9L, 1L, null, "Hi", Instant.parse("2026-12-03T08:51:59.450Z"));
        when(store.save(any())).thenReturn(view);
        AddCommentService service = new AddCommentService(new CommentRuleChain(List.of()), tasks, authors, store,
                events, new NewCommentFactory(clock));

        assertThat(service.addComment(new CommentCreateCommand(1L, 2L, "Hi"))).isSameAs(view);

        verify(store).save(new NewComment(1L, 2L, "Hi", Instant.parse("2026-12-03T08:51:59.450Z")));
        verify(events).commentAdded(9L, 1L, 2L);
    }

    @Test
    void missingTaskStopsBeforeAuthorLookupAndSave() {
        org.mockito.Mockito.doThrow(new NotFoundException("Task", 1L, null)).when(tasks).requireTask(1L);
        AddCommentService service = new AddCommentService(new CommentRuleChain(List.of()), tasks, authors, store,
                events, new NewCommentFactory(clock));

        assertThatThrownBy(() -> service.addComment(new CommentCreateCommand(1L, 2L, "Hi")))
                .isInstanceOf(NotFoundException.class);
        verify(authors, never()).requireAuthor(any());
        verify(store, never()).save(any());
    }

    @Test
    void listPublishesEventWithCount() {
        when(store.findByTask(4L)).thenReturn(List.of());
        List<CommentView> result = new ListCommentsService(tasks, store, events)
                .listComments(new CommentListQuery(4L));

        assertThat(result).isEmpty();
        verify(events).commentsListed(4L, 0);
    }
}
