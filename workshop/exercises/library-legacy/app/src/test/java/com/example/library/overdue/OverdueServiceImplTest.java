package com.example.library.overdue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.domain.Member;
import com.example.library.integration.FixedClockConfig;
import com.example.library.repository.BookRepository;
import com.example.library.repository.CopyRepository;
import com.example.library.repository.MemberRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(FixedClockConfig.class)
class OverdueServiceImplTest {

    @Autowired
    OverdueService overdueService;

    @Autowired
    BookRepository books;

    @Autowired
    MemberRepository members;

    @Autowired
    CopyRepository copies;

    private Book book;
    private Member member;

    private Copy copy(CopyStatus status, Instant dueAt) {
        if (book == null) {
            book = new Book();
            book.setTitle("Dune");
            book.setAuthor("Frank Herbert");
            book = books.save(book);
            member = new Member();
            member.setName("Ada");
            String email = UUID.randomUUID() + "@example.com";
            member.setEmail(email);
            member.setEmailKey(email);
            member = members.save(member);
        }
        Copy copy = new Copy();
        copy.setBook(book);
        copy.setStatus(status);
        if (status == CopyStatus.CHECKED_OUT) {
            copy.setMember(member);
            copy.setCheckedOutAt(dueAt.minusSeconds(14 * 86_400L));
            copy.setDueAt(dueAt);
        }
        return copies.save(copy);
    }

    @Test
    void listsOnlyLateCheckedOutCopiesMostOverdueFirst() {
        Instant now = FixedClockConfig.NOW;
        Copy lessLate = copy(CopyStatus.CHECKED_OUT, now.minusSeconds(3_600));
        Copy mostLate = copy(CopyStatus.CHECKED_OUT, now.minusSeconds(13 * 86_400L + 5));
        Copy onTime = copy(CopyStatus.CHECKED_OUT, now.plusSeconds(3_600));
        Copy dueNow = copy(CopyStatus.CHECKED_OUT, now);
        Copy available = copy(CopyStatus.AVAILABLE, null);
        Copy retired = copy(CopyStatus.RETIRED, null);

        List<OverdueEntry> entries = overdueService.findOverdue().stream()
                .filter(e -> e.copy().getBook().getId().equals(book.getId())).toList();

        assertEquals(List.of(mostLate.getId(), lessLate.getId()),
                entries.stream().map(e -> e.copy().getId()).toList());
        assertEquals(13, entries.get(0).daysOverdue());
        assertEquals(0, entries.get(1).daysOverdue());
        List<Long> ids = entries.stream().map(e -> e.copy().getId()).toList();
        assertTrue(!ids.contains(onTime.getId()) && !ids.contains(dueNow.getId())
                && !ids.contains(available.getId()) && !ids.contains(retired.getId()));
    }
}
