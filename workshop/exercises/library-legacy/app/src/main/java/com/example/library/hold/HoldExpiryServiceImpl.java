package com.example.library.hold;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.event.HoldExpiredEvent;
import com.example.library.repository.CopyRepository;
import com.example.library.reservation.ReservationRepository;
import com.example.library.service.CopyService;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Each copy is read by id, then locked and re-read before it is changed, in the same copy-then-book lock order as a
 * return, so a concurrent checkout by the holder or a cancel either wins before the lock or sees the result after it.
 */
@Service
public class HoldExpiryServiceImpl implements HoldExpiryService {

    private final CopyRepository copyRepository;
    private final CopyService copyService;
    private final ReservationRepository reservations;
    private final HoldService holds;
    private final ApplicationEventPublisher events;

    public HoldExpiryServiceImpl(CopyRepository copyRepository, CopyService copyService,
            ReservationRepository reservations, HoldService holds, ApplicationEventPublisher events) {
        this.copyRepository = copyRepository;
        this.copyService = copyService;
        this.reservations = reservations;
        this.holds = holds;
        this.events = events;
    }

    @Override
    @Transactional
    public int expireDueHolds(Instant now) {
        List<Long> due = copyRepository.findIdsWithHoldExpiredBy(CopyStatus.HELD, now);
        int expired = 0;
        for (Long copyId : due) {
            Copy copy = copyService.getForUpdate(copyId);
            Instant expiresAt = copy.getHoldExpiresAt();
            if (copy.getStatus() != CopyStatus.HELD || expiresAt == null || expiresAt.isAfter(now)) {
                continue;
            }
            Long memberId = copy.getHeldForMemberId();
            Long bookId = copy.getBook().getId();
            reservations.deleteByBookIdAndMemberId(bookId, memberId);
            holds.release(copy, now);
            copyService.save(copy);
            events.publishEvent(new HoldExpiredEvent(copyId, bookId, memberId, expiresAt));
            expired++;
        }
        return expired;
    }
}
