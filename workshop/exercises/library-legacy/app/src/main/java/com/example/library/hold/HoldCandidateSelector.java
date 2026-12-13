package com.example.library.hold;

import java.util.Optional;

/** Decides which waiting member a copy of a book that becomes free is held for. */
public interface HoldCandidateSelector {

    /** The member of the first reservation in the book's queue that does not already have a copy held for it. */
    Optional<Long> nextMemberFor(Long bookId);
}
