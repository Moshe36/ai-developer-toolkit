package com.example.library.payment;

import java.math.BigDecimal;
import java.util.List;

import com.example.library.domain.Payment;
import com.example.library.latefee.LateFeeUtils;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PaymentLedgerServiceImpl implements PaymentLedgerService {

    private final PaymentRepository payments;

    public PaymentLedgerServiceImpl(PaymentRepository payments) {
        this.payments = payments;
    }

    @Override
    public BigDecimal totalPaidBy(Long memberId) {
        BigDecimal sum = payments.sumAmountByMemberId(memberId);
        if (sum == null) {
            return PaymentConstants.NO_PAYMENTS;
        }
        return LateFeeUtils.exactScale(sum);
    }

    @Override
    public List<Payment> paymentsOf(Long memberId) {
        return payments.findByMemberIdOrderByPaidAtDescIdDesc(memberId);
    }
}
