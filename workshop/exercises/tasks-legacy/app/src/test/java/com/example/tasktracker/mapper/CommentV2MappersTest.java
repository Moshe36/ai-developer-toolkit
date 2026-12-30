package com.example.tasktracker.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.domain.Comment;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.NewComment;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.web.dto.AddCommentRequest;

class CommentV2MappersTest {

    @Test
    void factoryTruncatesClockToMillis() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-03T08:51:59.450999Z"), ZoneOffset.UTC);
        NewComment draft = new NewCommentFactory(clock).fromCommand(new CommentCreateCommand(1L, 2L, "Hi"));
        assertThat(draft).isEqualTo(new NewComment(1L, 2L, "Hi", Instant.parse("2026-12-03T08:51:59.450Z")));
    }

    @Test
    void entityMapperCopiesFields() {
        Task task = new Task();
        Member member = new Member();
        Instant at = Instant.parse("2026-01-01T00:00:00Z");
        Comment c = new CommentEntityMapper().toEntity(new NewComment(1L, 2L, "Hi", at), task, member);
        assertThat(c.getTask()).isSameAs(task);
        assertThat(c.getAuthor()).isSameAs(member);
        assertThat(c.getText()).isEqualTo("Hi");
        assertThat(c.getCreatedAt()).isEqualTo(at);
    }

    @Test
    void requestMapperBuildsCommandAndQuery() {
        CommentRequestMapperV2 mapper = new CommentRequestMapperV2();
        assertThat(mapper.toAddCommand(3L, new AddCommentRequest(4L, "x"))).isEqualTo(new CommentCreateCommand(3L, 4L, "x"));
        assertThat(mapper.toListQuery(3L).taskId()).isEqualTo(3L);
    }
}
