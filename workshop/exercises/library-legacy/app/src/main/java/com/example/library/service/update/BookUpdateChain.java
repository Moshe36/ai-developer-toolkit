package com.example.library.service.update;

import java.util.List;

import com.example.library.lending.Processor;

public class BookUpdateChain implements Processor<BookUpdateCommand, BookUpdateCommand> {

    private final List<BookUpdateStep> steps;

    public BookUpdateChain(List<BookUpdateStep> steps) {
        this.steps = List.copyOf(steps);
    }

    @Override
    public BookUpdateCommand process(BookUpdateCommand command) {
        BookUpdateCommand current = command;
        for (BookUpdateStep step : steps) {
            current = step.apply(current);
        }
        return current;
    }
}
