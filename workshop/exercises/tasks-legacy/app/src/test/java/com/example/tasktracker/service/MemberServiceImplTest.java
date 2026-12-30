package com.example.tasktracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.exception.EmailTakenException;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.mapper.MemberMapper;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.web.dto.CreateMemberRequest;

class MemberServiceImplTest {

    private final MemberRepository repository = mock(MemberRepository.class);
    private final MemberServiceImpl service = new MemberServiceImpl(repository, new MemberMapper());

    @Test
    void lowercasesEmailKeyAndKeepsOriginalEmail() {
        when(repository.existsByEmailKey("ada@example.com")).thenReturn(false);
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));
        var view = service.create(new CreateMemberRequest("Ada", "Ada@Example.com"));
        assertThat(view.email()).isEqualTo("Ada@Example.com");
    }

    @Test
    void duplicateEmailIsRejectedBeforeSaving() {
        when(repository.existsByEmailKey("ada@example.com")).thenReturn(true);
        assertThatThrownBy(() -> service.create(new CreateMemberRequest("Ada", "ADA@example.com")))
                .isInstanceOf(EmailTakenException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void uniqueConstraintRaceIsReportedAsEmailTaken() {
        when(repository.saveAndFlush(any(Member.class))).thenThrow(new DataIntegrityViolationException("dup"));
        assertThatThrownBy(() -> service.create(new CreateMemberRequest("Ada", "ada@example.com")))
                .isInstanceOf(EmailTakenException.class);
    }

    @Test
    void missingMemberReportsMemberIdField() {
        when(repository.findById(3L)).thenReturn(java.util.Optional.empty());
        assertThatThrownBy(() -> service.requireMember(3L))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getField()).isEqualTo("memberId"));
    }

    @Test
    void missingMemberReportsCallerSuppliedField() {
        when(repository.findById(4L)).thenReturn(java.util.Optional.empty());
        assertThatThrownBy(() -> service.requireMember(4L, "assigneeId"))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getField()).isEqualTo("assigneeId"));
    }

    @Test
    void changeEmailStoresNewEmailAndKeyAndPublishesEvent() {
        var events = mock(org.springframework.context.ApplicationEventPublisher.class);
        var svc = new MemberServiceImpl(repository, new MemberMapper(), events);
        Member member = new Member();
        member.setId(2L);
        member.setName("Ada");
        member.setEmail("ada@example.com");
        member.setEmailKey("ada@example.com");
        when(repository.findById(2L)).thenReturn(java.util.Optional.of(member));
        when(repository.existsByEmailKeyAndIdNot("ada@new.example.com", 2L)).thenReturn(false);
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));
        var view = svc.changeEmail(2L, "Ada@New.example.com");
        assertThat(view.email()).isEqualTo("Ada@New.example.com");
        assertThat(member.getEmailKey()).isEqualTo("ada@new.example.com");
        verify(events).publishEvent(new com.example.tasktracker.event.MemberEmailChangedEvent(
                2L, "ada@example.com", "Ada@New.example.com"));
    }

    @Test
    void changeEmailClashWithOtherMemberIsRejectedBeforeSaving() {
        Member member = new Member();
        member.setId(2L);
        when(repository.findById(2L)).thenReturn(java.util.Optional.of(member));
        when(repository.existsByEmailKeyAndIdNot("ada@example.com", 2L)).thenReturn(true);
        assertThatThrownBy(() -> service.changeEmail(2L, "ADA@example.com"))
                .isInstanceOf(EmailTakenException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeEmailUniqueConstraintRaceIsReportedAsEmailTaken() {
        Member member = new Member();
        member.setId(2L);
        when(repository.findById(2L)).thenReturn(java.util.Optional.of(member));
        when(repository.saveAndFlush(any(Member.class))).thenThrow(new DataIntegrityViolationException("dup"));
        assertThatThrownBy(() -> service.changeEmail(2L, "ada@example.com"))
                .isInstanceOf(EmailTakenException.class);
    }

    @Test
    void changeEmailOfUnknownMemberIsNotFound() {
        when(repository.findById(8L)).thenReturn(java.util.Optional.empty());
        assertThatThrownBy(() -> service.changeEmail(8L, "ada@example.com"))
                .isInstanceOf(NotFoundException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeNameStoresNewNameAndPublishesEvent() {
        var events = mock(org.springframework.context.ApplicationEventPublisher.class);
        var svc = new MemberServiceImpl(repository, new MemberMapper(), events);
        Member member = new Member();
        member.setId(2L);
        member.setName("Ada");
        member.setEmail("ada@example.com");
        member.setEmailKey("ada@example.com");
        when(repository.findById(2L)).thenReturn(java.util.Optional.of(member));
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));
        var view = svc.changeName(2L, "Ada King");
        assertThat(view.name()).isEqualTo("Ada King");
        assertThat(member.getEmail()).isEqualTo("ada@example.com");
        verify(events).publishEvent(new com.example.tasktracker.event.MemberNameChangedEvent(2L, "Ada", "Ada King"));
    }

    @Test
    void changeNameOfUnknownMemberIsNotFound() {
        when(repository.findById(8L)).thenReturn(java.util.Optional.empty());
        assertThatThrownBy(() -> service.changeName(8L, "Ada King")).isInstanceOf(NotFoundException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeNameRejectsBlankNameBeforeLookup() {
        assertThatThrownBy(() -> service.changeName(2L, " "))
                .isInstanceOf(com.example.tasktracker.exception.ValidationFailedException.class);
        verify(repository, never()).findById(any());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void getReturnsViewOfExistingMember() {
        Member member = new Member();
        member.setName("Ada");
        member.setEmail("ada@example.com");
        when(repository.findById(5L)).thenReturn(java.util.Optional.of(member));
        var view = service.get(5L);
        assertThat(view.name()).isEqualTo("Ada");
        assertThat(view.email()).isEqualTo("ada@example.com");
    }

    @Test
    void getOfMissingMemberIsNotFoundWithoutField() {
        when(repository.findById(6L)).thenReturn(java.util.Optional.empty());
        assertThatThrownBy(() -> service.get(6L))
                .isInstanceOfSatisfying(NotFoundException.class, e -> assertThat(e.getField()).isNull());
    }
}
