package com.example.library.service;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;

public interface CopyService extends EntityService<Copy, Long> {

    Copy addCopy(Long bookId);

    List<Copy> listForBook(Long bookId);

    List<Copy> listForBook(Long bookId, boolean includeRetired);

    Copy getForUpdate(Long copyId);

    Copy save(Copy copy);

    long countCheckedOutBy(Long memberId);

    long countOverdueBy(Long memberId, Instant now);
}
