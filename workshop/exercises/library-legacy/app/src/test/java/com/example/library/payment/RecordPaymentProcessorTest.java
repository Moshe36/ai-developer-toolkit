package com.example.library.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import com.example.library.balance.MemberBalanceService;
import com.example.library.domain.Member;
import com.example.library.domain.Payment;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.LibraryException;
import com.example.library.service.MemberService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class RecordPaymentProcessorTest {

    private static final Instant NOW = Instant.parse("2026-12-03T08:51:55Z");

    @Mock
    MemberService memberService;

    @Mock
    MemberBalanceService balances;

    @Mock
    PaymentRepository payments;

    @Mock
    ApplicationEventPublisher events;

    RecordPaymentProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new RecordPaymentProcessor(memberService, balances, payments, new PaymentMapper(),
                Clock.fixed(NOW, ZoneOffset.UTC), events);
        Member member = new Member();
        member.setId(5L);
        org.mockito.Mockito.lenient().when(memberService.getForUpdate(5L)).thenReturn(member);
    }

    @Test
    void recordsThePaymentAtTheClockTimeAndPublishesTheEvent() {
        when(balances.balanceOf(5L)).thenReturn(new BigDecimal("1.00"));
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            p.setId(11L);
            return p;
        });

        Payment saved = processor.process(new RecordPaymentCommand(5L, new BigDecimal("0.75")));

        assertThat(saved.getAmount()).isEqualTo(new BigDecimal("0.75"));
        assertThat(saved.getPaidAt()).isEqualTo(NOW);
        verify(events).publishEvent(new PaymentRecordedEvent(11L, 5L, new BigDecimal("0.75")));
    }

    @Test
    void payingTheWholeBalanceIsAllowed() {
        when(balances.balanceOf(5L)).thenReturn(new BigDecimal("0.75"));
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(processor.process(new RecordPaymentCommand(5L, new BigDecimal("0.75"))).getAmount())
                .isEqualTo(new BigDecimal("0.75"));
    }

    @Test
    void overpaymentIsAConflictAndStoresNothing() {
        when(balances.balanceOf(5L)).thenReturn(new BigDecimal("0.50"));

        assertThatThrownBy(() -> processor.process(new RecordPaymentCommand(5L, new BigDecimal("0.75"))))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.PAYMENT_EXCEEDS_BALANCE);
                    assertThat(e.getField()).isEqualTo("amount");
                });
        verify(payments, never()).saveAndFlush(any(Payment.class));
    }

    @Test
    void zeroAmountIsAValidationErrorOnAmount() {
        assertThatThrownBy(() -> processor.process(new RecordPaymentCommand(5L, BigDecimal.ZERO)))
                .isInstanceOfSatisfying(LibraryException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                    assertThat(e.getMessage()).isEqualTo("Field 'amount' must be greater than 0.");
                    assertThat(e.getField()).isEqualTo("amount");
                });
        verify(payments, never()).saveAndFlush(any(Payment.class));
    }
}
