package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import com.example.library.domain.Book;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.domain.Member;
import com.example.library.repository.BookRepository;
import com.example.library.repository.CopyRepository;
import com.example.library.repository.MemberRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class OverdueReportIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    MemberRepository members;

    @Autowired
    CopyRepository copies;

    private Copy checkedOut(Book book, Member member, Instant dueAt) {
        Copy copy = new Copy();
        copy.setBook(book);
        copy.setStatus(CopyStatus.CHECKED_OUT);
        copy.setMember(member);
        copy.setCheckedOutAt(dueAt.minusSeconds(14 * 86_400L));
        copy.setDueAt(dueAt);
        return copies.save(copy);
    }

    @Test
    void overdueReportOrdersMostOverdueFirstAndSkipsOnTimeCopies() throws Exception {
        Instant now = FixedClockConfig.NOW;
        Book book = new Book();
        String title = "Overdue-" + UUID.randomUUID();
        book.setTitle(title);
        book.setAuthor("Frank Herbert");
        book = books.save(book);
        Member member = new Member();
        String email = UUID.randomUUID() + "@example.com";
        member.setName("Ada Lovelace");
        member.setEmail(email);
        member.setEmailKey(email);
        member = members.save(member);

        Copy slightlyLate = checkedOut(book, member, now.minusSeconds(7_200));
        Copy veryLate = checkedOut(book, member, Instant.parse("2026-11-20T08:51:55Z"));
        checkedOut(book, member, now.plusSeconds(60));
        Copy available = new Copy();
        available.setBook(book);
        available.setStatus(CopyStatus.AVAILABLE);
        copies.save(available);

        String path = "$[?(@.bookTitle=='" + title + "')]";
        mvc.perform(get("/copies/overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path).value(org.hamcrest.Matchers.hasSize(2)))
                .andExpect(jsonPath(path + ".copyId").value(org.hamcrest.Matchers.contains(
                        veryLate.getId().intValue(), slightlyLate.getId().intValue())))
                .andExpect(jsonPath(path + ".daysOverdue").value(org.hamcrest.Matchers.contains(13, 0)))
                .andExpect(jsonPath(path + ".memberName").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("Ada Lovelace"))))
                .andExpect(jsonPath(path + ".dueAt").value(org.hamcrest.Matchers.contains(
                        "2026-11-20T08:51:55Z", "2026-12-03T06:51:55Z")));
    }
}
