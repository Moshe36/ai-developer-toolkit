package com.example.library.service.memberupdate;

import java.util.List;

import com.example.library.lending.Processor;

public class MemberUpdateChain implements Processor<MemberUpdateCommand, MemberUpdateCommand> {

    private final List<MemberUpdateStep> steps;

    public MemberUpdateChain(List<MemberUpdateStep> steps) {
        this.steps = List.copyOf(steps);
    }

    @Override
    public MemberUpdateCommand process(MemberUpdateCommand command) {
        MemberUpdateCommand current = command;
        for (MemberUpdateStep step : steps) {
            current = step.apply(current);
        }
        return current;
    }
}
