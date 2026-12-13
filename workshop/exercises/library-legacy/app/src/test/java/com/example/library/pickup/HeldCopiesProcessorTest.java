package com.example.library.pickup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.lending.Processor;
import com.example.library.pickup.port.out.LoadHeldCopiesPort;
import com.example.library.pickup.port.out.LoadMemberNamesPort;

import org.junit.jupiter.api.Test;

class HeldCopiesProcessorTest {

    static final Instant NOW = Instant.parse("2026-12-03T08:51:55Z");

    final LoadHeldCopiesPort held = mock(LoadHeldCopiesPort.class);
    final LoadMemberNamesPort names = mock(LoadMemberNamesPort.class);

    Processor<HeldCopiesCommand, List<HeldCopyEntry>> processor() {
        return new HeldCopiesProcessor(held, names);
    }

    static Copy copy(long id, long memberId, Instant expiresAt) {
        Book book = new Book();
        book.setTitle("Dune");
        Copy copy = new Copy();
        copy.setId(id);
        copy.setBook(book);
        copy.setStatus(CopyStatus.HELD);
        copy.setHeldForMemberId(memberId);
        copy.setHoldExpiresAt(expiresAt);
        return copy;
    }

    @Test
    void ordersBySoonestExpiryThenCopyIdAndDropsEndedHolds() {
        when(held.loadHeld()).thenReturn(List.of(copy(1, 7, NOW.plusSeconds(200)), copy(3, 8, NOW.plusSeconds(100)),
                copy(4, 8, NOW), copy(2, 7, NOW.plusSeconds(100))));
        when(names.loadNames(any())).thenReturn(Map.of(7L, "Ada", 8L, "Bob"));
        when(names.loadNames(java.util.Set.of(7L))).thenReturn(Map.of(7L, "Ada"));
        when(names.loadNames(java.util.Set.of(8L))).thenReturn(Map.of(8L, "Bob"));

        List<HeldCopyEntry> entries = processor().process(new HeldCopiesCommand(NOW));

        assertEquals(List.of(2L, 3L, 1L), entries.stream().map(e -> e.copy().getId()).toList());
        assertEquals(List.of("Ada", "Bob", "Ada"), entries.stream().map(HeldCopyEntry::memberName).toList());
    }

    @Test
    void nothingHeldGivesEmptyList() {
        when(held.loadHeld()).thenReturn(List.of());
        when(names.loadNames(any())).thenReturn(Map.of());

        assertEquals(List.of(), processor().process(new HeldCopiesCommand(NOW)));
    }
}
