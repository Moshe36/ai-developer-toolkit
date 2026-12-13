package com.example.tasktracker.port;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.port.in.AddCommentHandler;
import com.example.tasktracker.port.in.AddCommentUseCase;
import com.example.tasktracker.port.in.CommentHandler;
import com.example.tasktracker.port.in.CommentHandlerRegistry;
import com.example.tasktracker.port.in.ListCommentsHandler;
import com.example.tasktracker.port.in.ListCommentsUseCase;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.web.dto.CommentView;

class CommentHandlerRegistryTest {

    private final AddCommentUseCase add = mock(AddCommentUseCase.class);
    private final ListCommentsUseCase list = mock(ListCommentsUseCase.class);

    private CommentHandlerRegistry registry() {
        return new CommentHandlerRegistry(List.of(new AddCommentHandler(add), new ListCommentsHandler(list)));
    }

    @Test
    void dispatchesByInputType() {
        CommentCreateCommand command = new CommentCreateCommand(1L, 2L, "Hi");
        CommentListQuery query = new CommentListQuery(1L);
        CommentView view = new CommentView(1L, 1L, null, "Hi", null);
        when(add.addComment(command)).thenReturn(view);
        when(list.listComments(query)).thenReturn(List.of(view));

        CommentView added = registry().dispatch(command);
        List<CommentView> listed = registry().dispatch(query);

        assertThat(added).isSameAs(view);
        assertThat(listed).containsExactly(view);
    }

    @Test
    void rejectsUnknownInputAndDuplicates() {
        assertThatThrownBy(() -> registry().dispatch("nope")).isInstanceOf(IllegalArgumentException.class);
        List<CommentHandler<?, ?>> twice = List.of(new AddCommentHandler(add), new AddCommentHandler(add));
        assertThatThrownBy(() -> new CommentHandlerRegistry(twice)).isInstanceOf(IllegalStateException.class);
    }
}
