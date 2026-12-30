package com.example.library.payment;

import java.math.BigDecimal;
import java.util.List;

import com.example.library.domain.Payment;
import com.example.library.lending.Processor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final Processor<RecordPaymentCommand, Payment> recordProcessor;
    private final Processor<Long, List<Payment>> listProcessor;

    public PaymentServiceImpl(Processor<RecordPaymentCommand, Payment> recordProcessor,
            Processor<Long, List<Payment>> listProcessor) {
        this.recordProcessor = recordProcessor;
        this.listProcessor = listProcessor;
    }

    @Override
    @Transactional
    public Payment record(Long memberId, BigDecimal amount) {
        return recordProcessor.process(new RecordPaymentCommand(memberId, amount));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Payment> listForMember(Long memberId) {
        return listProcessor.process(memberId);
    }
}
