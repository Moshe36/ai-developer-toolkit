package com.example.library.lending;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyCondition;

import org.springframework.stereotype.Service;

@Service
public class LendingServiceImpl implements LendingService {

    private final Processor<CheckoutCommand, Copy> checkoutProcessor;
    private final Processor<ReturnCommand, Copy> returnProcessor;
    private final Processor<RetireCommand, Copy> retireProcessor;
    private final Processor<RenewCommand, Copy> renewProcessor;
    private final Processor<LostCommand, Copy> lostProcessor;

    public LendingServiceImpl(Processor<CheckoutCommand, Copy> checkoutProcessor,
            Processor<ReturnCommand, Copy> returnProcessor, Processor<RetireCommand, Copy> retireProcessor,
            Processor<RenewCommand, Copy> renewProcessor,
            Processor<LostCommand, Copy> lostProcessor) {
        this.lostProcessor = lostProcessor;
        this.renewProcessor = renewProcessor;
        this.checkoutProcessor = checkoutProcessor;
        this.returnProcessor = returnProcessor;
        this.retireProcessor = retireProcessor;
    }

    @Override
    public Copy checkout(Long copyId, Long memberId, Long loanDays) {
        return checkoutProcessor.process(new CheckoutCommand(copyId, memberId, loanDays));
    }

    @Override
    public Copy giveBack(Long copyId, CopyCondition condition) {
        return returnProcessor.process(new ReturnCommand(copyId, condition));
    }

    @Override
    public Copy retire(Long copyId) {
        return retireProcessor.process(new RetireCommand(copyId));
    }

    @Override
    public Copy renew(Long copyId) {
        return renewProcessor.process(new RenewCommand(copyId));
    }

    @Override
    public Copy reportLost(Long copyId) {
        return lostProcessor.process(new LostCommand(copyId));
    }
}
