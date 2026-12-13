package com.example.library.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.example.library.domain.Payment;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.service.MemberService;

import org.junit.jupiter.api.Test;

class ListPaymentsProcessorTest {

    private final MemberService memberService = mock(MemberService.class);
    private final PaymentLedgerService ledger = mock(PaymentLedgerService.class);
    private final ListPaymentsProcessor processor = new ListPaymentsProcessor(memberService, ledger);

    @Test
    void returnsTheLedgerOrderForAKnownMember() {
        Payment newer = new Payment();
        Payment older = new Payment();
        when(ledger.paymentsOf(3L)).thenReturn(List.of(newer, older));

        assertThat(processor.process(3L)).containsExactly(newer, older);
        verify(memberService).getRequired(3L);
    }

    @Test
    void unknownMemberIsNotFoundAndTheLedgerIsNotAsked() {
        when(memberService.getRequired(3L)).thenThrow(new ResourceNotFoundException("Member", 3L));

        assertThatThrownBy(() -> processor.process(3L)).isInstanceOfSatisfying(LibraryException.class,
                e -> assertThat(e.getCode()).isEqualTo(ErrorCode.NOT_FOUND));
        verify(ledger, never()).paymentsOf(3L);
    }
}
