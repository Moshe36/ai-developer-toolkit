package com.example.library.reservation;

public final class ReservationConstants {

    public static final String ENTITY_NAME = "Reservation";
    public static final String FIELD_MEMBER_ID = "memberId";
    public static final String MEMBER_ID_MESSAGE = "must not be null";
    public static final String FIELD_EDITION_BOOK_ID = "editionBookId";
    public static final String EDITION_MISMATCH_MESSAGE =
            "must name a book with the same title and author as the requested book";

    public static final String BOOK_RESERVATIONS_PATH = "/books/{bookId}/reservations";
    public static final String MEMBER_RESERVATION_PATH = "/books/{bookId}/reservations/{memberId}";

    private ReservationConstants() {
    }
}
