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

class MemberNameChangeConsistencyListenerTest {

    private final MemberRepository repository = mock(MemberRepository.class);
    private final MemberNameChangeConsistencyListener listener = new MemberNameChangeConsistencyListener(repository);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(MemberNameChangeConsistencyListener.class);

    @BeforeEach
    void attach() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detach() {
        logger.detachAppender(appender);
    }

    private Member member(String name) {
        Member member = new Member();
        member.setId(1L);
        member.setName(name);
        return member;
    }

    @Test
    void staysQuietWhenStoredNameMatchesTheEvent() {
        when(repository.findById(1L)).thenReturn(Optional.of(member("Ada King")));
        listener.onNameChanged(new MemberNameChangedEvent(1L, "Ada", "Ada King"));
        assertThat(appender.list).isEmpty();
    }

    @Test
    void warnsWhenStoredNameDiffersOrMemberIsMissing() {
        when(repository.findById(1L)).thenReturn(Optional.of(member("Ada")));
        listener.onNameChanged(new MemberNameChangedEvent(1L, "Ada", "Ada King"));
        when(repository.findById(2L)).thenReturn(Optional.empty());
        listener.onNameChanged(new MemberNameChangedEvent(2L, "Bob", "Bobby"));
        assertThat(appender.list).hasSize(2).allSatisfy(e -> assertThat(e.getLevel()).isEqualTo(Level.WARN));
    }
}