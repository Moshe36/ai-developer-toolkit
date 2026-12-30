package com.example.library.event;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.example.library.domain.Member;
import com.example.library.domain.MemberType;
import com.example.library.repository.MemberRepository;

import org.junit.jupiter.api.Test;

class MemberTypeListenersTest {

    private final MemberRepository members = mock(MemberRepository.class);
    private final MemberTypeIntegrityListener integrity = new MemberTypeIntegrityListener(members);
    private final MemberTypeChangedEvent event = new MemberTypeChangedEvent(3L, MemberType.STAFF, MemberType.STANDARD);

    private void stored(MemberType type) {
        Member member = new Member();
        member.setId(3L);
        member.setType(type);
        when(members.findById(3L)).thenReturn(Optional.of(member));
    }

    @Test
    void storedTypeThatMatchesTheChangeIsFine() {
        stored(MemberType.STANDARD);

        assertThatCode(() -> integrity.onMemberTypeChanged(event)).doesNotThrowAnyException();
        assertThatCode(() -> new MemberTypeAuditListener().onMemberTypeChanged(event)).doesNotThrowAnyException();
    }

    @Test
    void storedTypeThatDiffersAbortsTheTransaction() {
        stored(MemberType.STAFF);

        assertThatThrownBy(() -> integrity.onMemberTypeChanged(event)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void missingMemberAbortsTheTransaction() {
        when(members.findById(3L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> integrity.onMemberTypeChanged(event)).isInstanceOf(IllegalStateException.class);
    }
}
