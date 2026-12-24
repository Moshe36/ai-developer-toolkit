package com.example.library.fees.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;

import com.example.library.fees.dto.RecordWaiverCommand;
import com.example.library.fees.mapper.WaiverMapper;
import com.example.library.fees.model.Waiver;
import com.example.library.fees.repository.WaiverRepository;
import com.example.library.membership.model.Member;
import com.example.library.membership.service.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessResourceFailureException;

class SaveFailureCheckTest {
    @Test
    void storageFailureMustNotReturnASuccessfulWaiver() {
        MemberService members = mock(MemberService.class);
        MemberBalanceService balances = mock(MemberBalanceService.class);
        WaiverRepository waivers = mock(WaiverRepository.class);
        Member member = new Member();
        member.setId(5L);
        when(members.getForUpdate(5L)).thenReturn(member);
        when(balances.balanceOf(5L)).thenReturn(new BigDecimal("10.00"));
        when(waivers.saveAndFlush(any(Waiver.class)))
                .thenThrow(new DataAccessResourceFailureException("storage unavailable"));
        RecordWaiverProcessor processor = new RecordWaiverProcessor(members, balances, waivers,
                new WaiverMapper(), Clock.systemUTC(), mock(ApplicationEventPublisher.class));

        assertThatThrownBy(() -> processor.process(new RecordWaiverCommand(5L, BigDecimal.ONE, "Goodwill")))
                .isInstanceOf(DataAccessResourceFailureException.class);
    }
}
