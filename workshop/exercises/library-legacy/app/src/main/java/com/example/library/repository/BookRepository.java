package com.example.library.repository;

import java.util.List;
import java.util.Optional;

import com.example.library.domain.Book;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookRepository extends JpaRepository<Book, Long> {

    boolean existsByIsbn(String isbn);

    boolean existsByIsbnAndIdNot(String isbn, Long id);

    /** {@code pattern} is a LIKE pattern whose wildcards were escaped with {@code !}. */
    @Query("select b from Book b where lower(b.title) like lower(:pattern) escape '!' "
            + "or lower(b.author) like lower(:pattern) escape '!' order by b.id")
    List<Book> searchByTitleOrAuthor(@Param("pattern") String pattern);

    List<Book> findAllByOrderByIdAsc();

    /** Reserving takes this lock so that the book cannot be deleted before the reservation is saved. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select b from Book b where b.id = :id")
    Optional<Book> findByIdForShare(@Param("id") Long id);

    /** Placing a hold takes this lock so that two returned copies are never held for the same reservation. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Book b where b.id = :id")
    Optional<Book> findByIdForUpdate(@Param("id") Long id);
}