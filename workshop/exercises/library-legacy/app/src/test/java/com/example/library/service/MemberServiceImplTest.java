package com.example.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.library.domain.Member;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.repository.MemberRepository;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class MemberServiceImplTest {

    private final MemberRepository repository = mock(MemberRepository.class);
    private final com.example.library.repository.CopyRepository copyRepository =
            mock(com.example.library.repository.CopyRepository.class);
    private final org.springframework.context.ApplicationEventPublisher events =
            mock(org.springframework.context.ApplicationEventPublisher.class);
    private final MemberServiceImpl service = new MemberServiceImpl(repository, events,
            java.util.List.of(new com.example.library.service.removal.NoCheckedOutCopiesRemovalRule(copyRepository)));

    private Member member(String email) {
        Member member = new Member();
        member.setName("Ada");
        member.setEmail(email);
        return member;
    }

    @Test
    void emailKeyIsLowerCased() {
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));

        Member saved = service.create(member("Ada@Example.COM"));

        assertThat(saved.getEmailKey()).isEqualTo("ada@example.com");
        assertThat(saved.getEmail()).isEqualTo("Ada@Example.COM");
    }

    @Test
    void duplicateEmailIsRejectedCaseInsensitively() {
        when(repository.existsByEmailKey("ada@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(member("ADA@example.com")))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_USED);
                    assertThat(e.getField()).isEqualTo("email");
                });
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void concurrentDuplicateIsAlsoReportedAsConflict() {
        when(repository.saveAndFlush(any(Member.class))).thenThrow(new DataIntegrityViolationException("dup"));

        assertThatThrownBy(() -> service.create(member("ada@example.com")))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_USED));
    }

    @Test
    void updateReplacesFieldsAndRecomputesEmailKey() {
        Member existing = member("old@example.com");
        existing.setId(4L);
        existing.setEmailKey("old@example.com");
        when(repository.findById(4L)).thenReturn(java.util.Optional.of(existing));
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));
        Member changes = member(" Ada@Example.COM");
        changes.setName("Ada L.");

        Member saved = service.update(4L, changes);

        assertThat(saved.getId()).isEqualTo(4L);
        assertThat(saved.getName()).isEqualTo("Ada L.");
        assertThat(saved.getEmailKey()).isEqualTo("ada@example.com");
        verify(events).publishEvent(any(com.example.library.event.MemberUpdatedEvent.class));
    }

    @Test
    void updateThatChangesTheTypePublishesATypeChange() {
        Member existing = member("old@example.com");
        existing.setId(4L);
        existing.setType(com.example.library.domain.MemberType.STAFF);
        when(repository.findById(4L)).thenReturn(java.util.Optional.of(existing));
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));
        Member changes = member("old@example.com");
        changes.setType(com.example.library.domain.MemberType.STANDARD);

        Member saved = service.update(4L, changes);

        assertThat(saved.getType()).isEqualTo(com.example.library.domain.MemberType.STANDARD);
        verify(events).publishEvent(new com.example.library.event.MemberTypeChangedEvent(4L,
                com.example.library.domain.MemberType.STAFF, com.example.library.domain.MemberType.STANDARD));
    }

    @Test
    void updateThatKeepsTheTypePublishesNoTypeChange() {
        Member existing = member("old@example.com");
        existing.setId(4L);
        when(repository.findById(4L)).thenReturn(java.util.Optional.of(existing));
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));

        service.update(4L, member("old@example.com"));

        verify(events, never()).publishEvent(any(com.example.library.event.MemberTypeChangedEvent.class));
    }

    @Test
    void createWithoutATypeIsStandard() {
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));
        Member created = member("a@example.com");
        created.setType(null);

        assertThat(service.create(created).getType()).isEqualTo(com.example.library.domain.MemberType.STANDARD);
    }

    @Test
    void updateToEmailOfAnotherMemberIsConflict() {
        Member existing = member("old@example.com");
        when(repository.findById(4L)).thenReturn(java.util.Optional.of(existing));
        when(repository.existsByEmailKeyAndIdNot("taken@example.com", 4L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(4L, member("TAKEN@example.com")))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_USED);
                    assertThat(e.getField()).isEqualTo("email");
                });
        assertThat(existing.getEmail()).isEqualTo("old@example.com");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void removeWithCheckedOutCopiesIsConflict() {
        Member existing = member("a@example.com");
        existing.setId(5L);
        when(repository.findByIdForUpdate(5L)).thenReturn(java.util.Optional.of(existing));
        when(copyRepository.existsByMemberIdAndStatus(5L, com.example.library.domain.CopyStatus.CHECKED_OUT))
                .thenReturn(true);

        assertThatThrownBy(() -> service.remove(5L))
                .isInstanceOfSatisfying(LibraryException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.MEMBER_HAS_CHECKED_OUT_COPIES));
        verify(repository, never()).delete(any());
    }

    @Test
    void removeWithoutCheckedOutCopiesDeletes() {
        Member existing = member("a@example.com");
        existing.setId(5L);
        when(repository.findByIdForUpdate(5L)).thenReturn(java.util.Optional.of(existing));

        service.remove(5L);

        verify(repository).delete(existing);
        verify(events).publishEvent(any(com.example.library.event.MemberRemovedEvent.class));
    }

    @Test
    void newMemberGetsTheDefaultExpiryUnlessOneIsGiven() {
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));

        Member defaulted = service.create(member("a@example.com"));
        Member given = member("b@example.com");
        given.setExpiresAt(java.time.Instant.now().plusSeconds(3600));

        assertThat(defaulted.getExpiresAt()).isAfter(java.time.Instant.now().plus(java.time.Duration.ofDays(364)));
        assertThat(service.create(given).getExpiresAt()).isBefore(java.time.Instant.now().plusSeconds(3601));
    }

    @Test
    void pastExpiryIsRefusedOnCreateAndUpdate() {
        Member past = member("a@example.com");
        past.setExpiresAt(java.time.Instant.now().minusSeconds(10));
        Member existing = member("old@example.com");
        existing.setId(4L);
        existing.setEmailKey("old@example.com");
        existing.setExpiresAt(java.time.Instant.now().plusSeconds(3600));
        when(repository.findById(4L)).thenReturn(java.util.Optional.of(existing));

        assertThatThrownBy(() -> service.create(past)).isInstanceOfSatisfying(LibraryException.class,
                e -> assertThat(e.getField()).isEqualTo("expiresAt"));
        assertThatThrownBy(() -> service.update(4L, past)).isInstanceOfSatisfying(LibraryException.class,
                e -> assertThat(e.getField()).isEqualTo("expiresAt"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateWithoutExpiryKeepsTheCurrentOneAndWithOneReplacesIt() {
        java.time.Instant kept = java.time.Instant.now().plusSeconds(3600).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        Member existing = member("old@example.com");
        existing.setId(4L);
        existing.setEmailKey("old@example.com");
        existing.setExpiresAt(kept);
        when(repository.findById(4L)).thenReturn(java.util.Optional.of(existing));
        when(repository.saveAndFlush(any(Member.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(service.update(4L, member("old@example.com")).getExpiresAt()).isEqualTo(kept);

        Member changes = member("old@example.com");
        changes.setExpiresAt(kept.plusSeconds(7200));
        assertThat(service.update(4L, changes).getExpiresAt()).isEqualTo(kept.plusSeconds(7200));
    }}
