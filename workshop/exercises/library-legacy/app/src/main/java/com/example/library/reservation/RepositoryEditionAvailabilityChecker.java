package com.example.library.reservation;

import com.example.library.domain.Book;
import com.example.library.domain.CopyStatus;
import com.example.library.repository.CopyRepository;

import org.springframework.stereotype.Component;

@Component
public class RepositoryEditionAvailabilityChecker implements EditionAvailabilityChecker {

    private final CopyRepository copies;

    public RepositoryEditionAvailabilityChecker(CopyRepository copies) {
        this.copies = copies;
    }

    @Override
    public boolean otherEditionAvailable(Book book) {
        return copies.countOtherEditionCopies(book.getId(), book.getTitle(), book.getAuthor(),
                CopyStatus.AVAILABLE) > 0;
    }
}
