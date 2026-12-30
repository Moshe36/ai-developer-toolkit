package com.example.library.hold;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import com.example.library.domain.CopyStatus;
import com.example.library.reservation.Reservation;
import com.example.library.repository.CopyRepository;
import com.example.library.reservation.ReservationRepository;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class FirstUnservedReservationSelector implements HoldCandidateSelector {

    private final ReservationRepository reservations;
    private final CopyRepository copies;

    public FirstUnservedReservationSelector(ReservationRepository reservations, CopyRepository copies) {
        this.reservations = reservations;
        this.copies = copies;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Long> nextMemberFor(Long bookId) {
        Set<Long> served = new HashSet<>(copies.findHeldForMemberIds(bookId, CopyStatus.HELD));
        for (Reservation reservation : reservations.findByBookIdOrderByIdAsc(bookId)) {
            if (!served.contains(reservation.getMemberId())) {
                return Optional.of(reservation.getMemberId());
            }
        }
        return Optional.empty();
    }
}
