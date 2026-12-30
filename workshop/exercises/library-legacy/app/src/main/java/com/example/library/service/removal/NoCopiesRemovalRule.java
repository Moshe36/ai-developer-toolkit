package com.example.library.service.removal;

import com.example.library.domain.Book;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;
import com.example.library.repository.CopyRepository;

import org.springframework.stereotype.Component;

@Component
public class NoCopiesRemovalRule implements BookRemovalRule {

    private final CopyRepository copies;

    public NoCopiesRemovalRule(CopyRepository copies) {
        this.copies = copies;
    }

    public static StateConflictException hasCopies() {
        return new StateConflictException(ErrorCode.BOOK_HAS_COPIES,
                "A book that still has copies cannot be removed.", null);
    }

    @Override
    public void verify(Book book) {
        if (copies.existsByBookId(book.getId())) {
            throw hasCopies();
        }
    }
}
