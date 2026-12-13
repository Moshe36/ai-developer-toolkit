package com.example.tasktracker.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.config.FeatureProperties;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.web.dto.CommentView;

class SwitchingCommentProcessorsTest {

    private final ApplicationContext context = mock(ApplicationContext.class);
    private final FeatureProperties off = new FeatureProperties(false);
    private final FeatureProperties on = new FeatureProperties(false, false, false, false, false, false, false,
            false, false, true);

    @Test
    @SuppressWarnings("unchecked")
    void createFollowsTheFlag() {
        CommentView legacy = new CommentView(1L, 1L, null, "a", null);
        CommentView v2 = new CommentView(2L, 1L, null, "a", null);
        Processor<CommentCreateCommand, CommentView> legacyP = mock(Processor.class);
        Processor<CommentCreateCommand, CommentView> v2P = mock(Processor.class);
        CommentCreateCommand command = new CommentCreateCommand(1L, 1L, "a");
        when(legacyP.process(command)).thenReturn(legacy);
        when(v2P.process(command)).thenReturn(v2);
        when(context.getBean("commentCreateProcessor", Processor.class)).thenReturn(legacyP);
        when(context.getBean("commentCreateProcessorV2", Processor.class)).thenReturn(v2P);

        assertThat(new SwitchingCommentCreateProcessor(off, context).process(command)).isSameAs(legacy);
        assertThat(new SwitchingCommentCreateProcessor(on, context).process(command)).isSameAs(v2);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listFollowsTheFlag() {
        List<CommentView> legacy = List.of();
        List<CommentView> v2 = List.of();
        Processor<CommentListQuery, List<CommentView>> legacyP = mock(Processor.class);
        Processor<CommentListQuery, List<CommentView>> v2P = mock(Processor.class);
        CommentListQuery query = new CommentListQuery(1L);
        when(legacyP.process(query)).thenReturn(legacy);
        when(v2P.process(query)).thenReturn(v2);
        when(context.getBean("commentListProcessor", Processor.class)).thenReturn(legacyP);
        when(context.getBean("commentListProcessorV2", Processor.class)).thenReturn(v2P);

        assertThat(new SwitchingCommentListProcessor(off, context).process(query)).isSameAs(legacy);
        assertThat(new SwitchingCommentListProcessor(on, context).process(query)).isSameAs(v2);
    }
}
