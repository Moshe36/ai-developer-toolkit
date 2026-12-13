package com.example.library.popular;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Loan;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface PopularBooksRepository extends Repository<Loan, Long> {

    /**
     * Loans checked out in {@code [from, until)}, returned or not, grouped by the book of the loaned copy. Books
     * without such loans do not appear.
     */
    @Query("select new com.example.library.popular.PopularBookLoanCount(b.id, b.title, b.author, count(l)) "
            + "from Loan l join Copy c on c.id = l.copyId join c.book b "
            + "where l.checkedOutAt >= :from and l.checkedOutAt < :until "
            + "group by b.id, b.title, b.author order by count(l) desc, b.title asc, b.id asc")
    List<PopularBookLoanCount> countLoansByBook(@Param("from") Instant from, @Param("until") Instant until);
}
