package com.example.library.service.creation;

import java.util.List;

import com.example.library.domain.Book;
import com.example.library.lending.Processor;

public class BookCreationChain implements Processor<Book, Book> {

    private final List<BookCreationStep> steps;

    public BookCreationChain(List<BookCreationStep> steps) {
        this.steps = List.copyOf(steps);
    }

    @Override
    public Book process(Book book) {
        Book current = book;
        for (BookCreationStep step : steps) {
            current = step.apply(current);
        }
        return current;
    }
}
