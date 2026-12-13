package com.example.library.reservation;

import com.example.library.domain.CopyStatus;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.StateConflictException;
import com.example.library.repository.CopyRepository;

/** A book can only be reserved while none of its copies is {@code AVAILABLE}. */
public class CopyUnavailableStep implements ReservationStep {

    private final CopyRepository copies;

    public CopyUnavailableStep(CopyRepository copies) {
        this.copies = copies;
    }

    public static StateConflictException copyAvailable(Long bookId) {
        return new StateConflictException(ErrorCode.COPY_AVAILABLE,
                "Book " + bookId + " has an available copy and cannot be reserved.", null);
    }

    @Override
    public ReserveCommand apply(ReserveCommand command) {
        if (copies.existsByBookIdAndStatus(command.bookId(), CopyStatus.AVAILABLE)) {
            throw copyAvailable(command.bookId());
        }
        return command;
    }
}