package com.example.tasktracker.event;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

class CommentActivityListenerTest {

    @Test
    void delegatesToTheRecorder() {
        CommentActivityRecorder recorder = mock(CommentActivityRecorder.class);
        CommentAddedEvent event = new CommentAddedEvent(1L, 2L, 3L);
        new CommentActivityListener(recorder).onCommentAdded(event);
        verify(recorder).record(event);
    }
}
