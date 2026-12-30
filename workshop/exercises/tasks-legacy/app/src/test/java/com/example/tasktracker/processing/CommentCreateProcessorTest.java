package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.service.CommentService;
import com.example.tasktracker.web.dto.CommentView;

class CommentCreateProcessorTest {

    @Test
    void delegatesToTheCommentService() {
        CommentService service = mock(CommentService.class);
        CommentCreateCommand command = new CommentCreateCommand(1L, 2L, "Hi");
        CommentView view = new CommentView(3L, 1L, null, "Hi", Instant.parse("2026-01-01T00:00:00Z"));
        when(service.add(command)).thenReturn(view);

        assertThat(new CommentCreateProcessor(service).process(command)).isSameAs(view);
        verify(service).add(command);
    }
}
