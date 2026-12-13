package com.example.tasktracker.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.repository.MemberRepository;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

class MemberEmailChangeConsistencyListenerTest {

    private final MemberRepository repository = mock(MemberRepository.class);
    private final MemberEmailChangeConsistencyListener listener = new MemberEmailChangeConsistencyListener(repository);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(MemberEmailChangeConsistencyListener.class);

    @BeforeEach
    void attach() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detach() {
        logger.detachAppender(appender);
    }

    private Member member(String email) {
        Member member = new Member();
        member.setId(1L);
        member.setEmail(email);
        return member;
    }

    @Test
    void staysQuietWhenStoredEmailMatchesTheEvent() {
        when(repository.findById(1L)).thenReturn(Optional.of(member("ada@new.example.com")));
        listener.onEmailChanged(new MemberEmailChangedEvent(1L, "ada@example.com", "ada@new.example.com"));
        assertThat(appender.list).isEmpty();
    }

    @Test
    void warnsWhenStoredEmailDiffersOrMemberIsMissing() {
        when(repository.findById(1L)).thenReturn(Optional.of(member("ada@example.com")));
        listener.onEmailChanged(new MemberEmailChangedEvent(1L, "ada@example.com", "ada@new.example.com"));
        when(repository.findById(2L)).thenReturn(Optional.empty());
        listener.onEmailChanged(new MemberEmailChangedEvent(2L, "b@example.com", "c@example.com"));
        assertThat(appender.list).hasSize(2).allSatisfy(e -> assertThat(e.getLevel()).isEqualTo(Level.WARN));
    }
}
