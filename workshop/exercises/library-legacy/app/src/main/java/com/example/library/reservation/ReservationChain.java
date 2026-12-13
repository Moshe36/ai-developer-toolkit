package com.example.library.reservation;

import java.util.List;

import com.example.library.lending.Processor;

public class ReservationChain implements Processor<ReserveCommand, ReserveCommand> {

    private final List<ReservationStep> steps;

    public ReservationChain(List<ReservationStep> steps) {
        this.steps = List.copyOf(steps);
    }

    @Override
    public ReserveCommand process(ReserveCommand command) {
        ReserveCommand current = command;
        for (ReservationStep step : steps) {
            current = step.apply(current);
        }
        return current;
    }
}