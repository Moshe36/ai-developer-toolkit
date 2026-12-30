# API Reference

All requests and responses use JSON (`Content-Type: application/json`).

## Books

### POST /books

Create a book.

Request:
```json
{ "title": "Dune", "author": "Frank Herbert", "isbn": "978-0-306-40615-7", "publicationYear": 1965 }
```
`isbn` and `publicationYear` are optional. `isbn` must be a valid ISBN-10 or ISBN-13 (hyphens and spaces ignored; returned without them). `publicationYear` must be a four-digit year not in the future.

Response `201 Created`:
```json
{ "id": 1, "title": "Dune", "author": "Frank Herbert", "isbn": "9780306406157", "publicationYear": 1965 }
```
Books without these values return `null` for them.

Errors: `400` validation (blank `title` or `author`, invalid `isbn`, invalid `publicationYear`); `409` ISBN already used.

### GET /books

List books. Optional query parameter `search` filters by a case-insensitive partial match on title or author (e.g. `/books?search=herb`). No or blank `search` returns all books; no matches returns `[]`. Response `200 OK`:
```json
[ { "id": 1, "title": "Dune", "author": "Frank Herbert", "isbn": "9780306406157", "publicationYear": 1965 } ]
```

### GET /books/popular

Popular books report: books ordered by the number of loans started in a date range, highest first, ties by title. Optional query parameters `start` and `end` are ISO dates (`yyyy-MM-dd`, UTC, both days inclusive). `end` defaults to today (per the `Clock` bean) and `start` to 30 days before `end`. Books with no loans in the range are left out. Response `200 OK`:
```json
[ { "bookId": 1, "title": "Dune", "author": "Frank Herbert", "loanCount": 7, "reservationsWaiting": 2 } ]
```
`loanCount` counts loans whose checkout time is in the range, whether returned or not. `reservationsWaiting` is the book's current reservation queue size (including reservations whose copy is held but not yet picked up). No matches returns `[]`.

Errors: `400` `VALIDATION_FAILED` when `start` is after `end` (`field` is `start`); `400` `INVALID_PARAMETER` for an unparseable date.

### PUT /books/{bookId}

Replace a book's fields. The body and validation are the same as for `POST /books` (`title` and `author` required; `isbn` and `publicationYear` optional, and omitting them clears them). A book may keep its own ISBN. Response `200 OK`: the updated book object.

Errors: `400` validation; `404` book not found; `409` ISBN used by another book.

### DELETE /books/{bookId}

Remove a book. Response `204 No Content`.

Errors: `404` book not found; `409` book still has copies (`BOOK_HAS_COPIES`).

### POST /books/{bookId}/copies

Add a new physical copy to a book. No request body. Response `201 Created`:
```json
{ "id": 1, "bookId": 1, "status": "AVAILABLE", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0, "heldForMemberId": null, "holdExpiresAt": null, "condition": "GOOD" }
```
`condition` is the copy's current condition (`GOOD`, `WORN` or `DAMAGED`): that of its last return, `GOOD` for a new copy. All copy responses include it.

`status` is `AVAILABLE`, `HELD`, `CHECKED_OUT` or `RETIRED`. A `HELD` copy was returned while members were waiting: `heldForMemberId` is the member it is reserved for and `holdExpiresAt` is when the 3-day hold ends (both `null` otherwise). All copy responses include these two fields.

Errors: `404` book not found.

### GET /books/{bookId}/copies

List the copies of a book. Response `200 OK`: an array of copy objects as above. Retired copies are included with status `RETIRED`; pass `?includeRetired=false` to leave them out.
Errors: `400` invalid `includeRetired`; `404` book not found.

### POST /books/{bookId}/reservations

Reserve a book for a member. Only allowed when none of the book's copies is `AVAILABLE`.

Request:
```json
{ "memberId": 1 }
```
Response `201 Created`:
```json
{ "id": 1, "bookId": 1, "memberId": 1, "createdAt": "2026-12-03T08:51:55Z", "position": 1, "otherEditionAvailable": false }
```
`position` is the place in the book's first-come, first-served queue (1 = next). `otherEditionAvailable` is an informational hint: `true` when another book with the same title and author (a different edition) has an available copy.

The request may include an optional `editionBookId`, naming a book that is a different edition of the requested one. It must have the same title and author (otherwise `400`, `field` is `editionBookId`; `404` if it does not exist). The rule that no copy of the requested book may be available is unchanged.

Errors: `400` missing `memberId`; `404` book or member not found; `409` the member's membership has expired (`MEMBERSHIP_EXPIRED`, `field` is `memberId`), a copy is available (`COPY_AVAILABLE`) or the member already has a reservation for this book (`ALREADY_RESERVED`, `field` is `memberId`).

### GET /books/{bookId}/reservations

The queue for a book in order, each in the format above. No reservations returns `[]`. Errors: `404` book not found.

### GET /books/{bookId}/reservations/{memberId}

A member's reservation for the book, with their current `position`. Errors: `404` book, member or reservation not found.

### DELETE /books/{bookId}/reservations/{memberId}

Cancel the member's reservation; later members move up one place. Response `204 No Content`. Errors: `404` book, member or reservation not found.

When a copy of the book is returned, it is held for the first reservation in the queue that does not already have a copy (see `POST /copies/{copyId}/return`). The reservation stays in the queue until the hold is fulfilled by checkout, expires after 3 days, or is cancelled; in the last two cases the copy goes to the next member or becomes `AVAILABLE`.

Removing a member or a book also removes its reservations.
## Members

### POST /members

Create a member.

Request:
```json
{ "name": "Ada Lovelace", "email": "ada@example.com", "type": "STANDARD", "expiresAt": "2027-12-03T00:00:00Z" }
```
`type` is optional: `STANDARD` (default), `SENIOR` or `STAFF`. It sets the member's loan limit: 5, 8 and 12 copies respectively.

`expiresAt` is optional: when the membership ends, an ISO-8601 instant that must be in the future (otherwise `400`, `VALIDATION_FAILED`, `field` is `expiresAt`). It defaults to one year after creation.

Response `201 Created`:
```json
{ "id": 1, "name": "Ada Lovelace", "email": "ada@example.com", "blocked": false, "balance": 0.00, "type": "STANDARD", "expiresAt": "2027-12-03T08:51:55Z" }
```
All member responses include `type` and `expiresAt`.
A member whose `expiresAt` is not after the current time (per the `Clock` bean) has an expired membership: they cannot check out copies (`409`, `MEMBERSHIP_EXPIRED`) or make reservations (same code). Returns, renewals and payments still work.
`blocked` is `true` while the member has at least one overdue copy, a `balance` of 5.00 or more, or an expired membership (see `POST /copies/{copyId}/checkout`). All member responses include it.

`balance` is the member's outstanding balance: the sum of the late fees and lost-copy replacement fees on their loans minus the payments they have made (see `POST /members/{memberId}/payments`). It is `0.00` for members with no fees and is not affected by loans still on loan. A removed member has no balance, but their loan records keep their fees. All member responses include it.
Errors: `400` validation (blank `name`, missing or invalid `email`, unknown `type` with `field` `type`); `409` email already used.

### GET /members/{memberId}

Member details. Response `200 OK`: a member object as above, including `blocked`. Errors: `404` member not found.

### GET /members

List all members. Response `200 OK`: an array of member objects as above.

### PUT /members/{memberId}

Replace a member's name, email, type and optionally expiry. Same body and validation as `POST /members`. A member may keep their own email. Omitting `type` resets it to `STANDARD`. Omitting `expiresAt` keeps the current expiry; a future `expiresAt` sets it (a past or present one gives `400`), which reactivates an expired member. Lowering the type does not affect loans already open; it only applies to new checkouts. Response `200 OK`: the updated member object.

Errors: `400` validation; `404` member not found; `409` email used by another member.

### DELETE /members/{memberId}

Remove a member. Response `204 No Content`.

Errors: `404` member not found; `409` member has copies checked out (`MEMBER_HAS_CHECKED_OUT_COPIES`).

### POST /members/{memberId}/payments

Record a payment towards the member's late fees.

Request:
```json
{ "amount": 0.75 }
```
`amount` must be greater than 0 with at most 2 decimal places, and cannot exceed the member's current `balance`. The time is taken from the `Clock` bean.

Response `201 Created`:
```json
{ "id": 1, "memberId": 1, "amount": 0.75, "paidAt": "2026-12-03T08:51:55Z" }
```
Errors: `400` validation (`VALIDATION_FAILED`: missing, zero, negative or over-precise `amount`); `404` member not found; `409` amount larger than the balance (`PAYMENT_EXCEEDS_BALANCE`, `field` is `amount`).

Payments are permanent: they cannot be edited or deleted. A mistake is not corrected in place. Removing a member does not delete their payments.

### GET /members/{memberId}/payments

List the member's payments, newest first, in the format above. No payments returns `[]`. Errors: `404` member not found.

### GET /members/{memberId}/summary

A member's current standing, computed at request time (expired holds are applied first). Response `200 OK`:
```json
{ "memberId": 1, "copiesOnLoan": 2, "overdueCopies": 1, "reservationsWaiting": 1, "balance": 0.75, "loansRemaining": 3 }
```
`copiesOnLoan` counts copies currently checked out; `overdueCopies` those with `dueAt` before now; `reservationsWaiting` the member's reservations still in a queue (including ones whose copy is held for them but not yet picked up); `balance` is as on the member object; `loansRemaining` is the member's loan limit (5, 8 or 12 by `type`) minus `copiesOnLoan` (never below 0). Errors: `404` member (unknown or removed) not found.

## Lending

### POST /copies/{copyId}/checkout

Check out an available copy to a member. A `HELD` copy can only be checked out by the member it is held for; that checkout fulfils and removes their reservation.

Request:
```json
{ "memberId": 1, "loanDays": 14 }
```
`loanDays` is optional: the loan period in days, from 1 to 28 (default 14). `dueAt` is the checkout time plus the loan period.

Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "CHECKED_OUT", "memberId": 1, "checkedOutAt": "2026-12-03T08:51:55Z", "dueAt": "2026-12-17T08:51:55Z", "renewals": 0 }
```
Errors: `400` missing `memberId` or `loanDays` outside 1–28; `404` copy or member not found; `409` copy is already checked out or is retired, or the copy is held for another member (`COPY_HELD`, `field` is `memberId`), or the member already has their limit of copies checked out (5, 8 or 12 by `type`; `LOAN_LIMIT_REACHED`, `field` is `memberId`), or the member's membership has expired (`MEMBERSHIP_EXPIRED`, `field` is `memberId`), or the member has an overdue copy (`MEMBER_HAS_OVERDUE_COPIES`, `field` is `memberId`), or the member's balance is 5.00 or more (`MEMBER_FEE_LIMIT_REACHED`, `field` is `memberId`).

A member whose balance is 5.00 or more cannot check out until payments bring it below 5.00; a balance below 5.00 does not block. Returning and renewing are unaffected.

A member with at least one overdue copy (checked out, `dueAt` before now) cannot check out more until all overdue copies are returned. Copies on loan but not yet due do not block.

A member may have at most their type's limit (`STANDARD` 5, `SENIOR` 8, `STAFF` 12) of copies checked out at once; returned copies do not count.

### POST /copies/{copyId}/return

Return a checked-out copy. The body is optional:
```json
{ "condition": "WORN" }
```
`condition` is `GOOD`, `WORN` or `DAMAGED` (default `GOOD`); it is stored on the loan record and becomes the copy's current `condition`. A `DAMAGED` return does not retire the copy (see `GET /copies/damaged`). If a member is waiting in the book's reservation queue, the copy becomes `HELD` for the first of them (with `heldForMemberId` and `holdExpiresAt` = now + 3 days) instead of `AVAILABLE`. Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "AVAILABLE", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0 }
```
Errors: `400` `VALIDATION_FAILED` for an unknown `condition` (`field` is `condition`; nothing is changed); `404` copy not found; `409` copy is not checked out (including held) or is retired.

### POST /copies/{copyId}/renew

Extend the loan of a checked-out copy by 14 days from its current `dueAt`. No request body. Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "CHECKED_OUT", "memberId": 1, "checkedOutAt": "2026-12-03T08:51:55Z", "dueAt": "2026-12-31T08:51:55Z", "renewals": 1 }
```
A loan can be renewed at most twice, and not once it is overdue. The open loan record's `dueAt` is updated too.

Errors: `404` copy not found; `409` copy is not checked out (`COPY_NOT_CHECKED_OUT`) or is retired (`COPY_RETIRED`), has been renewed twice already (`RENEWAL_LIMIT_REACHED`), or is overdue (`LOAN_OVERDUE`).

### POST /copies/{copyId}/retire

Take an available copy out of circulation (lost or damaged); its record is kept. No request body. Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "RETIRED", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0 }
```
A retired copy cannot be checked out or returned.

Errors: `404` copy not found; `409` copy is already retired (`COPY_RETIRED`) or is checked out (`COPY_NOT_AVAILABLE`).

### POST /copies/{copyId}/lost

Report a checked-out copy lost. No request body. The copy becomes `RETIRED` (and is not passed to the reservation queue), its open loan is closed with `lost: true`, and the member is charged a replacement fee of 15.00, added to their `balance`. Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "RETIRED", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0, "heldForMemberId": null, "holdExpiresAt": null }
```
Errors: `404` copy not found; `409` copy is not checked out (`COPY_NOT_CHECKED_OUT`) or is retired (`COPY_RETIRED`).

### GET /copies/overdue

List checked-out copies whose `dueAt` is before the current time (per the `Clock` bean), most overdue first. Copies that are on time, available or retired are never included. Response `200 OK`:
```json
[ { "bookId": 1, "bookTitle": "Dune", "copyId": 1, "memberId": 1, "memberName": "Ada Lovelace", "dueAt": "2026-11-20T08:51:55Z", "daysOverdue": 13 } ]
```
`daysOverdue` is the number of full 24-hour days since `dueAt` (0 when less than a day late). No overdue copies returns `[]`.

### GET /copies/damaged

List copies whose current condition is `DAMAGED` (their last return was damaged), ordered by copy id. Retired copies are left out. A later return with another condition removes a copy from the list. Response `200 OK`: an array of copy objects (see `POST /books/{bookId}/copies`); no damaged copies returns `[]`.

### GET /copies/held

List copies currently held for a member awaiting pickup, soonest `holdExpiresAt` first (ties by copy id). Expired holds are applied first, so they are not listed (a chained hold for the next waiting member is). Response `200 OK`:
```json
[ { "bookId": 1, "bookTitle": "Dune", "copyId": 1, "memberId": 1, "memberName": "Ada Lovelace", "holdExpiresAt": "2026-12-06T08:51:55Z" } ]
```
No held copies returns `[]`.

### GET /copies/{copyId}/loans

List every loan of a copy, newest checkout first. Works for retired copies too. Response `200 OK`:
```json
[ { "id": 1, "copyId": 1, "memberId": 1, "checkedOutAt": "2026-12-03T08:51:55Z", "dueAt": "2026-12-17T08:51:55Z", "returnedAt": null, "lateFee": null, "lost": false, "replacementFee": null, "condition": null } ]
```
`lost` is `true` for a loan closed because the copy was reported lost (`POST /copies/{copyId}/lost`); then `returnedAt` is the time it was reported, `lateFee` is `0.00` and `replacementFee` is `15.00`. `replacementFee` is `null` for other loans.

`condition` is the condition recorded when the copy was returned (`GOOD`, `WORN` or `DAMAGED`); it is `null` while the copy is on loan, for lost loans and for loans returned before conditions existed.
`returnedAt` is `null` while the copy is still on loan. Returning a copy sets `returnedAt` on its open record; no new record is created.

`lateFee` is `null` while the copy is on loan. When an overdue copy is returned the fee is recorded: 0.25 per full 24-hour day past `dueAt` at the time of return, capped at 10.00 per loan. On-time returns, and returns less than a full day late, have a fee of `0.00`, as do loans returned before late fees existed. The fee never changes after the return. A copy with no loans returns `[]`.

Errors: `404` copy not found.

### GET /members/{memberId}/loans

List every loan of a member, newest checkout first, in the same format as above. Loans are kept after they are returned.

Errors: `404` member not found.

Loan records are permanent. Removing a member does not delete their loans; they remain visible through `GET /copies/{copyId}/loans` (with the old `memberId`).

## Error envelope

Every error response has this shape:

```json
{ "code": "VALIDATION_FAILED", "message": "Field 'title' must not be blank.", "field": "title" }
```

- `code`: short machine-readable string.
- `message`: readable sentence.
- `field`: the offending request field, or `null` when no single field is to blame.

| Status | code | When |
|--------|------|------|
| 400 | `VALIDATION_FAILED` | A request field failed validation (`field` is set) |
| 400 | `MALFORMED_REQUEST` | Body missing or not valid JSON |
| 400 | `INVALID_PARAMETER` | A path value such as an id has the wrong type |
| 404 | `NOT_FOUND` | Book, copy or member does not exist |
| 409 | `EMAIL_ALREADY_USED` | A member with that email exists (`field` is `email`) |
| 409 | `ISBN_ALREADY_USED` | A book with that ISBN exists (`field` is `isbn`) |
| 409 | `BOOK_HAS_COPIES` | Removing a book that has copies |
| 409 | `MEMBER_HAS_CHECKED_OUT_COPIES` | Removing a member who has copies checked out |
| 409 | `COPY_NOT_AVAILABLE` | Checking out a copy that is already checked out |
| 409 | `LOAN_LIMIT_REACHED` | Checking out a copy to a member who already has their limit (5, 8 or 12 by type) of copies checked out (`field` is `memberId`) |
| 409 | `COPY_NOT_CHECKED_OUT` | Returning or renewing a copy that is not checked out |
| 409 | `COPY_RETIRED` | Retiring, checking out, returning or renewing a retired copy |
| 409 | `RENEWAL_LIMIT_REACHED` | Renewing a loan that was already renewed twice |
| 409 | `LOAN_OVERDUE` | Renewing an overdue loan |
| 409 | `COPY_HELD` | Checking out a copy that is held for another member (`field` is `memberId`) |
| 409 | `COPY_AVAILABLE` | Reserving a book that has an available copy |
| 409 | `ALREADY_RESERVED` | Member already has a reservation for the book (`field` is `memberId`) |
| 409 | `PAYMENT_EXCEEDS_BALANCE` | Recording a payment larger than the member's balance (`field` is `amount`) |
| 409 | `MEMBER_HAS_OVERDUE_COPIES` | Checking out a copy to a member who has an overdue copy (`field` is `memberId`) |
| 409 | `MEMBER_FEE_LIMIT_REACHED` | Checking out a copy to a member whose balance is 5.00 or more (`field` is `memberId`) |
