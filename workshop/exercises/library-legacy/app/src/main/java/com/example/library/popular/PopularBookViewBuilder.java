package com.example.library.popular;

public final class PopularBookViewBuilder {

    private Long bookId;
    private String title;
    private String author;
    private long loanCount;
    private long reservationsWaiting;

    private PopularBookViewBuilder() {
    }

    public static PopularBookViewBuilder aView() {
        return new PopularBookViewBuilder();
    }

    public static PopularBookViewBuilder from(PopularBookLoanCount row) {
        return aView().bookId(row.bookId()).title(row.title()).author(row.author()).loanCount(row.loanCount());
    }

    public PopularBookViewBuilder bookId(Long bookId) {
        this.bookId = bookId;
        return this;
    }

    public PopularBookViewBuilder title(String title) {
        this.title = title;
        return this;
    }

    public PopularBookViewBuilder author(String author) {
        this.author = author;
        return this;
    }

    public PopularBookViewBuilder loanCount(long loanCount) {
        this.loanCount = loanCount;
        return this;
    }

    public PopularBookViewBuilder reservationsWaiting(long reservationsWaiting) {
        this.reservationsWaiting = reservationsWaiting;
        return this;
    }

    public PopularBookView build() {
        return new PopularBookView(bookId, title, author, loanCount, reservationsWaiting);
    }
}
