# Library Lending Backend

A small Spring Boot REST backend for a library. It keeps track of books, the physical copies of each book, library members, and which member currently has which copy.

## What it does

- Create and list **books** (title and author, plus an optional ISBN and publication year to tell editions apart). The list can be filtered with `GET /books?search=text` (case-insensitive partial match on title or author).
- Add physical **copies** to a book. Each copy is either `AVAILABLE`, `HELD` (reserved for a waiting member), `CHECKED_OUT` or `RETIRED`.
- **Retire** an available copy that is lost or damaged (`POST /copies/{id}/retire`); its history is kept. `GET /books/{id}/copies?includeRetired=false` hides retired copies.
- Create and list **members** (name, email address, an optional type: `STANDARD`, `SENIOR` or `STAFF`, and an optional membership expiry).
- Edit (`PUT`) and remove (`DELETE`) books and members.
- **Overdue report**: GET /copies/overdue lists checked-out copies past their due date (book, copy, member, due date, full days overdue), most overdue first.
- **Held copies report**: `GET /copies/held` lists copies currently held for a member (book, copy, member, hold expiry), soonest expiry first, for staff shelving the pickup desk.
- **Popular books report**: `GET /books/popular?start=2026-11-01&end=2026-11-30` lists books by number of loans started in the range, most borrowed first, with the number of reservations currently waiting.
- **Renew** a checked-out copy (`POST /copies/{id}/renew`): extends the due date by 14 days; copies show their `renewals` count.
- **Check out** an available copy to a member, and **return** a checked-out copy.
- **Loan history**: every checkout creates a permanent loan record (copy, member, checkout time, due date, return time, late fee). `GET /members/{id}/loans` and `GET /copies/{id}/loans` list them, newest first.
- **Copy condition**: a return may record the copy's condition (`GOOD`, `WORN` or `DAMAGED`); it is stored on the loan and shown in loan history, and `GET /copies/damaged` lists copies whose last return was `DAMAGED`.
- **Fee payments**: record that a member paid some or all of their late fees (`POST /members/{id}/payments`) and list their payment history (`GET /members/{id}/payments`).
- **Member summary**: `GET /members/{id}/summary` shows copies on loan, overdue copies, waiting reservations, balance and loans remaining before the member's loan limit (5, 8 or 12 by type; current state; 404 for unknown or removed members). Waiting reservations include those with a copy held but not yet picked up.
- Lost copies: `POST /copies/{id}/lost` on a checked-out copy retires it, closes the loan as lost and charges the member a 15.00 replacement fee.
- **Reservations**: when no copy of a book is available, members queue for it (POST /books/{id}/reservations). The queue is first-come, first-served; members can see their position and cancel (/books/{id}/reservations/{memberId}).

## Business rules

- A book needs a non-blank title and author; a member needs a non-blank name and a valid email address.
- A book's `isbn` is optional; when given it must be a valid ISBN-10 or ISBN-13 (check digit verified; hyphens and spaces are ignored and it is stored without them). ISBNs are unique; a duplicate gives `409`.
- A book's `publicationYear` is optional; when given it must be a four-digit year not in the future (per the `Clock` bean). Books without these values behave as before.
- Member email addresses are unique (compared case-insensitively). A duplicate gives `409`.
- A new copy always starts as `AVAILABLE`, and copies can only be added to an existing book.
- Only an `AVAILABLE` copy can be checked out; otherwise the request fails with `409`.
- Only a `CHECKED_OUT` copy can be returned; otherwise the request fails with `409`.
- Only a `CHECKED_OUT` copy can be renewed (otherwise `409`, `COPY_NOT_CHECKED_OUT`). A renewal adds 14 days to the current due date (also updating the open loan record). A loan can be renewed at most twice (`RENEWAL_LIMIT_REACHED`), and an overdue loan (due date before now) cannot be renewed (`LOAN_OVERDUE`). The `renewals` count is shown on the copy and resets on checkout and return.
- Only an `AVAILABLE` copy can be retired. A retired copy cannot be checked out or returned, and retiring it again gives `409`.
- A checked-out copy records the borrowing member and the checkout time (taken from the injectable `java.time.Clock` bean). Returning it clears both.
- Every checkout gets a due date (`dueAt`): 14 days after the checkout time by default. The checkout request may include an optional `loanDays` between 1 and 28; a value outside that range gives `400` (`VALIDATION_FAILED`). Returning the copy clears `dueAt`.
- A member has a `type`: `STANDARD` (default), `SENIOR` or `STAFF`, shown on member responses. It is optional on create and edit (omitting it on edit resets it to `STANDARD`); an unknown value gives `400` (`VALIDATION_FAILED`, `field` is `type`). The type sets the loan limit: 5 for `STANDARD`, 8 for `SENIOR`, 12 for `STAFF`. Lowering a type does not affect loans already open; it only matters for new checkouts.
- A member may have at most their type's loan limit (5 by default) of copies checked out at once. A checkout that would exceed this fails with `409` (`LOAN_LIMIT_REACHED`). Only copies currently on loan count, so returning a copy frees a slot immediately; past loans do not count.
- A member who has at least one overdue copy (checked out with a due date before now) cannot check out another: `409` (`MEMBER_HAS_OVERDUE_COPIES`). Copies on loan but not yet due do not block; once all overdue copies are returned the member can borrow again. Member responses (`GET /members/{id}`, list, create, update) include a `blocked` flag.
- A member whose `balance` is 5.00 or more cannot check out a copy: `409` (`MEMBER_FEE_LIMIT_REACHED`, `field` is `memberId`). A balance below 5.00 does not block. The `blocked` flag on member responses is `true` if the member is blocked for overdue copies or for fees; paying the balance below 5.00 unblocks immediately. Returning and renewing are not affected.
- Returning a copy completes its open loan record (sets `returnedAt`) rather than creating a new one. Loan records are never deleted: retired copies keep their history, and a removed member's loans stay visible via the copy's history.
- Editing uses the same validation as creating; a book may keep its own ISBN and a member their own email, but another record's value gives `409`.
- A book can only be removed when it has no copies; a member only when they have no copies checked out (otherwise `409`).
- Referencing (or editing/removing) a book, copy or member that does not exist gives `404`.
- A member can reserve a book only when none of its copies is AVAILABLE (otherwise 409, COPY_AVAILABLE; a book with no copies at all counts as having none available). A member has at most one reservation per book (409, ALREADY_RESERVED). A reservation's position is 1 + the number of earlier reservations for the book, so cancelling closes the queue up. Removing a member or book removes its reservations.
- When a copy is returned and the book has a reservation without a copy, the copy becomes `HELD` for the first such member (`heldForMemberId`, `holdExpiresAt`) instead of `AVAILABLE`. Only that member can check it out; anyone else gets `409` (`COPY_HELD`). A held copy cannot be returned, renewed or retired. The hold lasts 3 days; then the reservation expires (is removed) and the copy is held for the next member in the queue, or becomes `AVAILABLE` if nobody is waiting. Expiry is applied when the book or copy is next accessed, using the `Clock` bean, and a chained hold starts when the previous one expired. Checking out the held copy fulfils and removes the reservation. Cancelling a reservation (or removing its member) that holds a copy passes the copy on the same way. The holder is still subject to the loan limit and overdue rules at checkout.
- **Copy condition**: a return may record the copy's condition (`GOOD`, `WORN` or `DAMAGED`); it is stored on the loan and shown in loan history, and `GET /copies/damaged` lists copies whose last return was `DAMAGED`.
- Late fees: returning an overdue copy records a `lateFee` on the loan: 0.25 per full day overdue at return, at most 10.00 per loan. On-time or less-than-a-day-late returns (and loans returned before this feature) have a fee of 0; loans still on loan show `null`. The fee is fixed at return and never changes.
- Member balance: member responses include `balance`, the late fees on the member's loans minus the payments they have made; 0 with no fees. Removing a member removes their balance, but their loan records and payments are kept.
- Payments: staff record a payment for a member with `POST /members/{id}/payments` (`amount`; the time comes from the `Clock` bean). The amount must be positive with at most 2 decimal places (otherwise `400`, `VALIDATION_FAILED`) and cannot exceed the member's current balance (`409`, `PAYMENT_EXCEEDS_BALANCE`). `GET /members/{id}/payments` lists them, newest first. Payments are permanent: there is no edit or delete, so a mistake is not corrected in place.
- Lost copies: only a `CHECKED_OUT` copy can be reported lost (`409`, `COPY_NOT_CHECKED_OUT`; `COPY_RETIRED` if already retired). The copy becomes `RETIRED` (it is not held for the reservation queue; waiting members keep waiting) and its open loan is closed (`returnedAt` set) with `lost: true` and a `replacementFee` of 15.00 (late fee 0.00). The fee is added to the member's `balance` (so it can block checkouts and is payable like late fees). The copy no longer counts towards the loan limit or overdue block.
- Held copies: `GET /copies/held` lists copies with status `HELD` ordered by `holdExpiresAt` (ties by copy id). Expired holds are applied first (using the `Clock` bean), so they are not listed and a chained hold appears for the next member. No held copies returns `[]`.
- Popular books: `start` and `end` are optional ISO dates (`yyyy-MM-dd`, UTC, both inclusive); `end` defaults to today (per the `Clock` bean) and `start` to 30 days before `end`. `start` after `end` gives `400` (`VALIDATION_FAILED`, `field` is `start`). A loan counts when its checkout time falls in the range (returned or not). Books with no loans in the range are omitted; ties are ordered by title. `reservationsWaiting` is the book's current queue size (including reservations with a copy held but not yet picked up).
- Editions: books sharing title and author but differing in ISBN or year are separate books. A reservation request may include an optional `editionBookId` naming another edition of the requested book (`400` if title or author differ, `404` if unknown). Reservation responses carry `otherEditionAvailable`, an informational hint that another edition has an available copy. Existing reservations are unchanged.
- Membership expiry: a member has an `expiresAt` instant, one year after creation by default; it may be given on create and edit and must be in the future (`400`, `VALIDATION_FAILED`, `field` is `expiresAt`). Omitting it on edit keeps the current value. A member whose expiry is not after now (per the `Clock` bean) cannot check out or reserve (`409`, `MEMBERSHIP_EXPIRED`, `field` is `memberId`); returns, renewals and payments still work. The `blocked` flag is `true` for an expired membership, and editing with a future `expiresAt` reactivates the member. Member responses show `expiresAt`.
- Every error uses the same JSON envelope (see [docs/api.md](docs/api.md)).

## Build, test, run

Requires Java 21 and Maven.

```
mvn package      # build
mvn test         # run the API tests
mvn spring-boot:run
```

The app listens on `http://localhost:8080` and uses an in-memory H2 database, so data is lost on restart.

The full endpoint reference is in [docs/api.md](docs/api.md).
