package com.example.library.service.creation;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import com.example.library.repository.BookRepository;
import com.example.library.validation.PublicationYearPolicy;

public final class BookCreationChainFactory {

    private BookCreationChainFactory() {
    }

    /** Steps run in order: year, ISBN format (which also normalizes it), ISBN uniqueness. */
    public static BookCreationChain create(BookRepository repository, Clock clock) {
        List<BookCreationStep> steps = new ArrayList<>(fieldSteps(clock));
        steps.add(new IsbnUniquenessStep(repository));
        return new BookCreationChain(steps);
    }

    /** The field checks shared by creation and update: year, then ISBN format (which also normalizes it). */
    public static List<BookCreationStep> fieldSteps(Clock clock) {
        return List.of(
                new PublicationYearStep(new PublicationYearPolicy(clock)),
                new IsbnFormatStep());
    }
}
