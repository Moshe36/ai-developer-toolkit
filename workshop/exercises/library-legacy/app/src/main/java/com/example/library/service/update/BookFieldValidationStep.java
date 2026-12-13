package com.example.library.service.update;

import java.util.List;

import com.example.library.service.creation.BookCreationStep;

/** Runs the same field checks that book creation uses (year, then ISBN format and normalization). */
public class BookFieldValidationStep implements BookUpdateStep {

    private final List<BookCreationStep> fieldSteps;

    public BookFieldValidationStep(List<BookCreationStep> fieldSteps) {
        this.fieldSteps = List.copyOf(fieldSteps);
    }

    @Override
    public BookUpdateCommand apply(BookUpdateCommand command) {
        for (BookCreationStep step : fieldSteps) {
            step.apply(command.changes());
        }
        return command;
    }
}
