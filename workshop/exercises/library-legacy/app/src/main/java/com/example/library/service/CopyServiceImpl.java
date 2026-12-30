package com.example.library.service;

import java.time.Instant;
import java.util.List;

import com.example.library.constants.ConditionConstants;
import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.repository.CopyRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CopyServiceImpl extends AbstractBaseEntityServiceImpl<Copy, Long> implements CopyService {

    private final CopyRepository copyRepository;
    private final BookService bookService;

    public CopyServiceImpl(CopyRepository repository, BookService bookService) {
        super(repository, "Copy");
        this.copyRepository = repository;
        this.bookService = bookService;
    }

    @Override
    @Transactional
    public Copy addCopy(Long bookId) {
        Book book = bookService.getRequired(bookId);
        Copy copy = new Copy();
        copy.setBook(book);
        copy.setStatus(CopyStatus.AVAILABLE);
        copy.setCondition(ConditionConstants.DEFAULT_CONDITION);
        return copyRepository.save(copy);
    }

    @Override
    public List<Copy> listForBook(Long bookId) {
        return listForBook(bookId, true);
    }

    @Override
    public List<Copy> listForBook(Long bookId, boolean includeRetired) {
        bookService.getRequired(bookId);
        if (includeRetired) {
            return copyRepository.findByBookIdOrderByIdAsc(bookId);
        }
        return copyRepository.findByBookIdAndStatusNotOrderByIdAsc(bookId, CopyStatus.RETIRED);
    }

    @Override
    @Transactional
    public Copy getForUpdate(Long copyId) {
        return copyRepository.findByIdForUpdate(copyId)
                .orElseThrow(() -> new ResourceNotFoundException(entityName(), copyId));
    }

    @Override
    public long countCheckedOutBy(Long memberId) {
        return copyRepository.countByMemberIdAndStatus(memberId, CopyStatus.CHECKED_OUT);
    }

    @Override
    public long countOverdueBy(Long memberId, Instant now) {
        return copyRepository.countOverdueByMember(memberId, CopyStatus.CHECKED_OUT, now);
    }

    @Override
    @Transactional
    public Copy save(Copy copy) {
        return copyRepository.save(copy);
    }
}
