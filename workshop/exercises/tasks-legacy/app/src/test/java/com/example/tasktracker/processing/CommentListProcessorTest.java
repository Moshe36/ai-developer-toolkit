package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.service.CommentService;
import com.example.tasktracker.web.dto.CommentView;

class CommentListProcessorTest {

    @Test
    void delegatesToTheCommentService() {
        CommentService service = mock(CommentService.class);
        CommentListQuery query = new CommentListQuery(4L);
        List<CommentView> views = List.of();
        when(service.list(query)).thenReturn(views);

        assertThat(new CommentListProcessor(service).process(query)).isSameAs(views);
        verify(service).list(query);
    }
}
