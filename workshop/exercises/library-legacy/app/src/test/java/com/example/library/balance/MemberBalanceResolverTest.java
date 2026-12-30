package com.example.library.balance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import com.example.library.domain.Member;

import org.junit.jupiter.api.Test;

class MemberBalanceResolverTest {

    private final MemberBalanceService service = mock(MemberBalanceService.class);
    private final MemberBalanceResolver resolver = new MemberBalanceResolver(service);
    private final Member member = new Member();

    MemberBalanceResolverTest() {
        member.setId(3L);
    }

    @Test
    void passesThroughANonNegativeBalance() {
        when(service.balanceOf(member)).thenReturn(new BigDecimal("2.50"));

        assertThat(resolver.balanceOf(member)).isEqualTo(new BigDecimal("2.50"));
    }

    @Test
    void rejectsANegativeBalance() {
        when(service.balanceOf(member)).thenReturn(new BigDecimal("-0.25"));

        assertThatThrownBy(() -> resolver.balanceOf(member)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsAMissingBalance() {
        when(service.balanceOf(member)).thenReturn(null);

        assertThatThrownBy(() -> resolver.balanceOf(member)).isInstanceOf(IllegalStateException.class);
    }
}