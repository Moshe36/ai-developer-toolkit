package com.example.library.event;

import com.example.library.reservation.ReservationCancelledEvent;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.hold.HoldService;
import com.example.library.repository.CopyRepository;
import com.example.library.service.CopyService;

import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * A copy held for a member whose reservation is cancelled, or who is removed, goes to the next member in the queue
 * or becomes available. Runs after the reservation cleanup ({@code @Order(10)}), so the reservation is already gone
 * when the next member is chosen. Each copy is locked and re-read before it is changed, in the same copy-then-book
 * lock order as a return.
 */
@Component
public class HoldReleaseListener {

    private final CopyRepository copyRepository;
    private final CopyService copyService;
    private final HoldService holds;
    private final Clock clock;

    public HoldReleaseListener(CopyRepository copyRepository, CopyService copyService, HoldService holds,
            Clock clock) {
        this.copyRepository = copyRepository;
        this.copyService = copyService;
        this.holds = holds;
        this.clock = clock;
    }

    @EventListener
    @Order(20)
    public void onReservationCancelled(ReservationCancelledEvent event) {
        release(copyRepository.findIdsHeldForMemberOfBook(event.bookId(), event.memberId(), CopyStatus.HELD),
                event.memberId());
    }

    @EventListener
    @Order(20)
    public void onMemberRemoved(MemberRemovedEvent event) {
        release(copyRepository.findIdsHeldForMember(event.memberId(), CopyStatus.HELD), event.memberId());
    }

    private void release(List<Long> copyIds, Long memberId) {
        Instant now = Instant.now(clock);
        for (Long copyId : copyIds) {
            Copy copy = copyService.getForUpdate(copyId);
            if (copy.getStatus() == CopyStatus.HELD && memberId.equals(copy.getHeldForMemberId())) {
                holds.release(copy, now);
                copyService.save(copy);
            }
        }
    }
}
