package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.event.MemberWipLimitChangedEvent;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.mapper.MemberMapper;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.web.dto.CreateMemberRequest;

class MemberWipLimitServiceTest {

    private final MemberRepository repository = mock(MemberRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final MemberServiceImpl service = new MemberServiceImpl(repository, new MemberMapper(), events, () -> 4);

    @Test
    void createGivesTheConfiguredDefaultLimit() {
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.create(new CreateMemberRequest("Ada", "ada@example.com")).wipLimit()).isEqualTo(4);
    }

    @Test
    void changeWipLimitStoresLimitAndPublishesEvent() {
        Member member = new Member();
        member.setId(2L);
        when(repository.findById(2L)).thenReturn(Optional.of(member));
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));
        assertThat(service.changeWipLimit(2L, 9).wipLimit()).isEqualTo(9);
        assertThat(member.getWipLimit()).isEqualTo(9);
        verify(events).publishEvent(new MemberWipLimitChangedEvent(2L, 5, 9));
    }

    @Test
    void changeWipLimitRejectsOutOfRangeBeforeLookup() {
        assertThatThrownBy(() -> service.changeWipLimit(2L, 0)).isInstanceOf(ValidationFailedException.class);
        assertThatThrownBy(() -> service.changeWipLimit(2L, 21)).isInstanceOf(ValidationFailedException.class);
        verify(repository, never()).findById(any());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeWipLimitOfUnknownMemberIsNotFound() {
        when(repository.findById(8L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.changeWipLimit(8L, 3)).isInstanceOf(NotFoundException.class);
        verify(repository, never()).saveAndFlush(any());
    }
}