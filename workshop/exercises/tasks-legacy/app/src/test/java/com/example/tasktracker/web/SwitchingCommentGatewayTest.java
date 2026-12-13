package com.example.tasktracker.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.web.dto.AddCommentRequest;
import com.example.tasktracker.web.dto.CommentView;

class SwitchingCommentGatewayTest {

    @Test
    void routesByFlag() {
        ApplicationContext context = mock(ApplicationContext.class);
        CommentGateway legacy = mock(CommentGateway.class);
        CommentGateway v2 = mock(CommentGateway.class);
        when(context.getBean("commentFacade", CommentGateway.class)).thenReturn(legacy);
        when(context.getBean("commentFacadeV2", CommentGateway.class)).thenReturn(v2);
        CommentView fromLegacy = new CommentView(1L, 1L, null, "a", null);
        CommentView fromV2 = new CommentView(2L, 1L, null, "a", null);
        AddCommentRequest request = new AddCommentRequest(1L, "a");
        when(legacy.addComment(1L, request)).thenReturn(fromLegacy);
        when(v2.addComment(1L, request)).thenReturn(fromV2);
        when(legacy.listComments(1L)).thenReturn(List.of(fromLegacy));
        when(v2.listComments(1L)).thenReturn(List.of(fromV2));
        FeatureProperties on = new FeatureProperties(false, false, false, false, false, false, false, false, false,
                true);

        assertThat(new SwitchingCommentGateway(new FeatureProperties(false), context).addComment(1L, request))
                .isSameAs(fromLegacy);
        assertThat(new SwitchingCommentGateway(on, context).addComment(1L, request)).isSameAs(fromV2);
        assertThat(new SwitchingCommentGateway(on, context).listComments(1L)).containsExactly(fromV2);
        assertThat(new SwitchingCommentGateway(new FeatureProperties(false), context).listComments(1L))
                .containsExactly(fromLegacy);
    }
}
