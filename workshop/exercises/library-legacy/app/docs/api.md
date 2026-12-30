# API Reference

All requests and responses use JSON (`Content-Type: application/json`).

## Books

### POST /books

Create a book.

Request:
```json
{ "title": "Dune", "author": "Frank Herbert", "isbn": "978-0-306-40615-7", "publicationYear": 1965 }
```
`isbn` and `publicationYear` are optional. `isbn` must be a valid ISBN-10 or ISBN-13 (hyphens and spaces are ignored; it is returned without them, with a trailing `X` upper-case). `publicationYear` must be a four-digit year (1000 or later) that is not in the future. ISBNs are unique across books.

Response `201 Created`:
```json
{ "id": 1, "title": "Dune", "author": "Frank Herbert", "isbn": "9780306406157", "publicationYear": 1965 }
```
Books without these values return `null` for them.

Errors: `400` validation (blank `title` or `author`, invalid `isbn`, invalid `publicationYear`; `field` names the offending field); `409` ISBN already used.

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

Replace a book's fields. The body and validation are the same as for `POST /books` (`title` and `author` required; `isbn` and `publicationYear` optional, and omitting them clears them). A book may keep its own ISBN; an ISBN used by another book is rejected. Response `200 OK`: the updated book object, e.g.
```json
{ "id": 1, "title": "Dune Messiah", "author": "Frank Herbert", "isbn": "9780306406157", "publicationYear": 1969 }
```
Errors: `400` validation, or `bookId` is not a number; `404` book not found; `409` ISBN used by another book.

### DELETE /books/{bookId}

Remove a book. Only a book with no copies can be removed. Response `204 No Content` with an empty body.

Errors: `400` `bookId` is not a number; `404` book not found; `409` book still has copies (`BOOK_HAS_COPIES`).

### POST /books/{bookId}/copies

Add a new physical copy to a book. No request body. Response `201 Created`:
```json
{ "id": 1, "bookId": 1, "status": "AVAILABLE", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0, "heldForMemberId": null, "holdExpiresAt": null, "condition": "GOOD" }
```
Errors: `400` `bookId` is not a number; `404` book not found.

Every copy response has the fields above, including `condition`: `GOOD`, `WORN` or `DAMAGED`, that of the copy's last return (`GOOD` for a new copy). `status` is `AVAILABLE`, `HELD`, `CHECKED_OUT` or `RETIRED`. A `HELD` copy was returned while members were waiting: `heldForMemberId` is the member it is reserved for and `holdExpiresAt` is when the 3-day hold ends; both are `null` for every other status.

### GET /books/{bookId}/copies

List the copies of a book, ordered by id. Retired copies are included with status `RETIRED`; pass `?includeRetired=false` to leave them out (`true` is the default). Response `200 OK`:
```json
[ { "id": 1, "bookId": 1, "status": "AVAILABLE", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0, "heldForMemberId": null, "holdExpiresAt": null, "condition": "GOOD" } ]
```
Errors: `400` `bookId` is not a number, or `includeRetired` is not `true`/`false` (`INVALID_PARAMETER`, `field` `includeRetired`); `404` book not found.

### POST /books/{bookId}/reservations

Reserve a book for a member. Only allowed when none of the book's copies is `AVAILABLE`.

Request:
```json
{ "memberId": 1 }
```
Response `201 Created`:
```json
{ "id": 1, "bookId": 1, "memberId": 1, "createdAt": "2026-12-03T08:51:55Z", "position": 1 }
```
`position` is the place in the book's first-come, first-served queue (1 = next).

Errors: `400` missing `memberId`; `404` book or member not found; `409` the member's membership has expired (`MEMBERSHIP_EXPIRED`, `field` `memberId`), a copy is available (`COPY_AVAILABLE`) or the member already has a reservation for this book (`ALREADY_RESERVED`, `field` is `memberId`).

### GET /books/{bookId}/reservations

The queue for a book in order, each in the format above. No reservations returns `[]`. Errors: `404` book not found.

### GET /books/{bookId}/reservations/{memberId}

A member's reservation for the book, with their current `position`. Errors: `404` book, member or reservation not found.

### DELETE /books/{bookId}/reservations/{memberId}

Cancel the member's reservation; later members move up one place. Response `204 No Content`. Errors: `404` book, member or reservation not found.

Removing a member or a book also removes its reservations.

## Members
### POST /members

Create a member. Email addresses are unique, ignoring case.

Request:
```json
{ "name": "Ada Lovelace", "email": "ada@example.com", "type": "STANDARD", "expiresAt": "2027-12-03T00:00:00Z" }
```
Response `201 Created`:
```json
{ "id": 1, "name": "Ada Lovelace", "email": "ada@example.com", "blocked": false, "balance": 0.00, "type": "STANDARD", "expiresAt": "2027-12-03T08:51:55Z" }
```
`type` is optional: `STANDARD` (default), `SENIOR` or `STAFF`; any other value is a validation error on `type`. It sets the member's loan limit: 5, 8 and 12 copies respectively (see `POST /copies/{copyId}/checkout`). All member responses include `type`.

`expiresAt` is optional: when the membership ends, an ISO-8601 instant (e.g. `2027-12-03T00:00:00Z`) that must be in the future; otherwise `400` `VALIDATION_FAILED` with `field` `expiresAt` (also for text that is not an ISO-8601 instant). It defaults to one year after creation (whole seconds, UTC). All member responses include `expiresAt`. A member whose `expiresAt` is not after the current time of the `Clock` bean has an expired membership: they cannot check out copies (`409` `MEMBERSHIP_EXPIRED`, `field` `memberId`) or make reservations (same code). Returns, renewals and payments still work.

`blocked` is `true` while the member has at least one overdue copy (checked out, `dueAt` strictly before the current time of the `Clock` bean) a `balance` of 5.00 or more (see `POST /copies/{copyId}/checkout`) or an expired membership, and `false` otherwise. Paying the balance below 5.00 clears the fee part immediately. All member responses include it.

`balance` is the member's outstanding balance: the sum of the late fees and lost-copy replacement fees on their loans minus the payments they have made, with two decimals (see `POST /members/{memberId}/payments`). It is `0.00` for members with no fees and is not affected by loans still on loan or by other members. A removed member has no balance, but their loan records keep their fees. All member responses include it.

Errors: `400` validation (blank `name`, missing or invalid `email`, unknown `type` with `field` `type`, `expiresAt` not in the future with `field` `expiresAt`); `409` email already used.

### GET /members/{memberId}

Member details, in the same format as above (including `blocked` and `balance`). Response `200 OK`: a member object.

Errors: `400` `memberId` is not a number; `404` member not found.

### GET /members

List all members. Response `200 OK`:
```json
[ { "id": 1, "name": "Ada Lovelace", "email": "ada@example.com", "blocked": false, "balance": 0.00, "type": "STANDARD", "expiresAt": "2027-12-03T08:51:55Z" } ]
```

### PUT /members/{memberId}

Replace a member's name, email, type and optionally expiry. Omitting `expiresAt` keeps the current expiry; a future `expiresAt` sets it (a past or present one gives `400`, `field` `expiresAt`), which reactivates an expired member. Omitting `type` resets it to `STANDARD`; lowering the type does not affect loans already open, it only applies to new checkouts. Same body and validation as `POST /members`; email uniqueness is still ignoring case. A member may keep their own email. Response `200 OK`: the updated member object.

Errors: `400` validation, or `memberId` is not a number; `404` member not found; `409` email used by another member (`EMAIL_ALREADY_USED`).

### DELETE /members/{memberId}

Remove a member. Only a member with no copies checked out can be removed. Response `204 No Content` with an empty body.

Errors: `400` `memberId` is not a number; `404` member not found; `409` member has copies checked out (`MEMBER_HAS_CHECKED_OUT_COPIES`).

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
Errors: `400` validation (`VALIDATION_FAILED`, `field` is `amount`: missing, zero, negative or over-precise); `404` member not found; `409` amount larger than the balance (`PAYMENT_EXCEEDS_BALANCE`, `field` is `amount`).

Payments are permanent: they cannot be edited or deleted. A mistake is not corrected in place. Removing a member does not delete their payments.

### GET /members/{memberId}/payments

List the member's payments, newest first, in the format above. No payments returns `[]`. Errors: `404` member not found.

### GET /members/{memberId}/summary

A member's current standing, computed at request time (expired holds are applied first). Response `200 OK`:
```json
{ "memberId": 1, "copiesOnLoan": 2, "overdueCopies": 1, "reservationsWaiting": 1, "balance": 0.75, "loansRemaining": 3 }
```
`copiesOnLoan` counts copies currently checked out; `overdueCopies` those with `dueAt` before now (per the `Clock` bean); `reservationsWaiting` the member's reservations still in a queue (including ones whose copy is held for them but not yet picked up); `balance` is as on the member object; `loansRemaining` is the member's loan limit (5, 8 or 12 by `type`) minus `copiesOnLoan` (never below 0). Errors: `404` member (unknown or removed) not found.
## Lending

### POST /copies/{copyId}/checkout

Check out an available copy to a member. A `HELD` copy can only be checked out by the member it is held for; that checkout fulfils and removes their reservation, and anyone else gets `409 COPY_HELD`. The checkout time comes from the server clock, in UTC, in whole seconds.

Request:
```json
{ "memberId": 1, "loanDays": 14 }
```
`loanDays` is optional (`null` counts as omitted): the loan period in days, a whole number from 1 to 28 inclusive, defaulting to 14. The due date `dueAt` is the checkout time plus the loan period, in UTC. It is shown while the copy is checked out and is `null` otherwise (available and retired copies, and after a return).

Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "CHECKED_OUT", "memberId": 1, "checkedOutAt": "2026-12-03T08:51:55Z", "dueAt": "2026-12-17T08:51:55Z", "renewals": 0, "heldForMemberId": null, "holdExpiresAt": null, "condition": "GOOD" }
```
Errors: `400` missing `memberId`, `loanDays` outside 1-28 (`VALIDATION_FAILED`, `field` `loanDays`, message ``Field 'loanDays' must be between 1 and 28 days.``), missing or malformed body, or `copyId` not a number; `404` copy or member not found; `409` copy is already checked out or is retired (`COPY_NOT_AVAILABLE` / `COPY_RETIRED`), the copy is held for another member (`COPY_HELD`, `field` is `memberId`), the member already has their limit of copies checked out (5, 8 or 12 by `type`; `LOAN_LIMIT_REACHED`, `field` is `memberId`), the member's membership has expired (`MEMBERSHIP_EXPIRED`, `field` is `memberId`), the member has an overdue copy (`MEMBER_HAS_OVERDUE_COPIES`, `field` is `memberId`), or the member's balance is 5.00 or more (`MEMBER_FEE_LIMIT_REACHED`, `field` is `memberId`).

A member whose `balance` is 5.00 or more cannot check out until payments bring it below 5.00; a balance below 5.00 does not block. The fee check runs after the overdue check, and a refused checkout changes nothing. Returning and renewing are not affected.

A member with at least one overdue copy (checked out, `dueAt` strictly before the current time of the `Clock` bean) cannot check out more until every overdue copy has been returned; copies on loan but not yet due do not block. The overdue check runs after the copy-status and loan-limit checks, and a refused checkout changes nothing.

A member may have at most their type's limit of copies checked out at once: `STANDARD` 5, `SENIOR` 8, `STAFF` 12. Lowering a member's type does not affect loans already open; the new limit only applies to new checkouts. Only copies currently on loan count: returning a copy frees a slot immediately, and past loans are ignored. The limit is checked after the copy itself, so an unavailable or retired copy is reported as such even for a member at the limit.

### POST /copies/{copyId}/return

Return a checked-out copy. The body is optional: `{ "condition": "WORN" }`. `condition` is `GOOD`, `WORN` or `DAMAGED` (exact upper-case names; default `GOOD`, also for an empty body, `{}` or `"condition": null`). It is stored on the loan record (`condition` in the loan history) and becomes the copy's current `condition`. A `DAMAGED` return does not retire the copy. An unknown value is `400 VALIDATION_FAILED` (`field` `condition`) and nothing is changed. If a member is waiting in the book's reservation queue, the copy becomes `HELD` for the first of them who does not already have a copy held (`heldForMemberId`, and `holdExpiresAt` = now + 3 days) instead of `AVAILABLE`. The reservation stays in the queue until the hold is fulfilled by checkout, expires after 3 days, or is cancelled; in the last two cases (and when the member is removed) the copy goes to the next member, who gets a new 3-day hold, or becomes `AVAILABLE`. An expired hold is ended before the next request that shows or depends on it, and by a background job every minute, so `GET /books/{bookId}/copies`, reservations and checkouts always reflect it; the expired member's reservation is gone (`404` on `GET`/`DELETE /books/{bookId}/reservations/{memberId}`). Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "AVAILABLE", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0, "heldForMemberId": null, "holdExpiresAt": null, "condition": "GOOD" }
```
Errors: `400` `VALIDATION_FAILED` for an unknown `condition` (`field` `condition`); `400` `copyId` is not a number; `404` copy not found; `409` copy is not checked out or is retired (`COPY_NOT_CHECKED_OUT` / `COPY_RETIRED`); a held copy is not checked out.

### POST /copies/{copyId}/renew

Extend the loan of a checked-out copy by 14 days from its current `dueAt` (not from the current time). No request body. Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "CHECKED_OUT", "memberId": 1, "checkedOutAt": "2026-12-03T08:51:55Z", "dueAt": "2026-12-31T08:51:55Z", "renewals": 1, "heldForMemberId": null, "holdExpiresAt": null, "condition": "GOOD" }
```
`renewals` is the number of renewals of the current loan; it is shown on every copy object and is `0` for copies that are not on loan (a return or a new checkout starts again at `0`). A loan can be renewed at most twice, and not once it is overdue (its `dueAt` strictly before the current time of the `Clock` bean). The `dueAt` of the open loan record (`GET /copies/{copyId}/loans`) is updated too; no new record is created.

Errors: `400` `copyId` is not a number; `404` copy not found; `409` copy is not checked out (`COPY_NOT_CHECKED_OUT`) or is retired (`COPY_RETIRED`), has been renewed twice already (`RENEWAL_LIMIT_REACHED`), or is overdue (`LOAN_OVERDUE`). A refused renewal changes nothing.

### POST /copies/{copyId}/retire

Take an available copy out of circulation (lost or damaged); its record is kept and it still appears in copy lists. No request body. Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "RETIRED", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0, "heldForMemberId": null, "holdExpiresAt": null, "condition": "GOOD" }
```
A retired copy cannot be checked out or returned, and retirement is permanent.

Errors: `400` `copyId` is not a number; `404` copy not found; `409` copy is already retired (`COPY_RETIRED`) or is checked out (`COPY_NOT_AVAILABLE`).

### POST /copies/{copyId}/lost

Report a checked-out copy lost. No request body. The copy becomes `RETIRED` (and is not passed to the reservation queue, so the next member keeps waiting), its open loan is closed with `lost: true`, and the member is charged a replacement fee of 15.00, added to their `balance`. The copy stops counting towards the member's loan limit and overdue block at once; the fee counts towards the fee limit like any other (a `balance` of 5.00 or more blocks checkout until payments bring it below). Response `200 OK`:
```json
{ "id": 1, "bookId": 1, "status": "RETIRED", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0, "heldForMemberId": null, "holdExpiresAt": null, "condition": "GOOD" }
```
A lost copy is retired for good: it cannot be checked out, returned, renewed or reported lost again.

Errors: `400` `copyId` is not a number; `404` copy not found; `409` copy is not checked out, including available and held copies (`COPY_NOT_CHECKED_OUT`), or is retired (`COPY_RETIRED`).

### GET /copies/overdue

List the checked-out copies that are late, most overdue first (ties are ordered by copy id). A copy is overdue when its `dueAt` is strictly before the current time of the `Clock` bean; copies that are on time (or due exactly now), available or retired are never included. Response `200 OK`:
```json
[ { "bookId": 1, "bookTitle": "Dune", "copyId": 1, "memberId": 1, "memberName": "Ada Lovelace", "dueAt": "2026-11-20T08:51:55Z", "daysOverdue": 13 } ]
```
`daysOverdue` is the number of full 24-hour days between `dueAt` and now (`0` when less than a day late). When nothing is overdue the response is `[]`. There is no request body and no query parameter.

### GET /copies/damaged

List the copies whose current condition is `DAMAGED`, that is, whose last return was recorded as damaged (`POST /copies/{copyId}/return`), ordered by copy id. Retired copies are left out; a damaged copy that is on loan or held is still listed with its current status. A later return with another condition (`GOOD` or `WORN`) removes the copy from the list. Response `200 OK`: an array of copy objects, in the format of `POST /books/{bookId}/copies`:
```json
[ { "id": 1, "bookId": 1, "status": "AVAILABLE", "memberId": null, "checkedOutAt": null, "dueAt": null, "renewals": 0, "heldForMemberId": null, "holdExpiresAt": null, "condition": "DAMAGED" } ]
```
No damaged copies gives `[]`. There is no request body and no query parameter.

### GET /copies/held

List the copies currently held for a member awaiting pickup at the desk, soonest `holdExpiresAt` first (ties by copy id). Expired holds (a hold whose `holdExpiresAt` is not after the current time of the `Clock` bean) are applied first, so they are not listed; a hold chained to the next waiting member is. Response `200 OK`:
```json
[ { "bookId": 1, "bookTitle": "Dune", "copyId": 1, "memberId": 1, "memberName": "Ada Lovelace", "holdExpiresAt": "2026-12-06T08:51:55Z" } ]
```
When nothing is held the response is `[]`. There is no request body and no query parameter.

### GET /copies/{copyId}/loans

List every loan of a copy, newest checkout first (ties: newest record first). Works for retired copies too. Response `200 OK`:
```json
[ { "id": 1, "copyId": 1, "memberId": 1, "checkedOutAt": "2026-12-03T08:51:55Z", "dueAt": "2026-12-17T08:51:55Z", "returnedAt": null, "lateFee": null, "lost": false, "replacementFee": null, "condition": null } ]
```
`returnedAt` is `null` while the copy is still on loan. Returning a copy sets `returnedAt` on its open record; no new record is created. A copy with no loans gives `[]`. All times are UTC, in whole seconds.

`lateFee` is `null` while the copy is on loan. When an overdue copy is returned the fee is recorded on the loan: 0.25 per full 24-hour day past `dueAt` at the time of return, capped at 10.00 per loan. On-time returns, and returns less than a full day late, have a fee of `0.00`, as do loans returned before late fees existed. The fee never changes after the return.

`lost` is `true` for a loan closed because the copy was reported lost (`POST /copies/{copyId}/lost`); then `returnedAt` is the time it was reported, `lateFee` is `0.00` and `replacementFee` is `15.00`. `replacementFee` is `null` for every other loan, and `lost` is `false`.

`condition` is the condition recorded when the copy was returned (`GOOD`, `WORN` or `DAMAGED`). It is `null` while the copy is on loan, for lost loans, and for loans returned before conditions existed.

Errors: `400` `copyId` is not a number (`INVALID_PARAMETER`); `404` copy not found.

### GET /members/{memberId}/loans

List every loan of a member, newest checkout first, in the same format as above. Loans are kept after they are returned. A member with no loans gives `[]`.

Errors: `400` `memberId` is not a number (`INVALID_PARAMETER`); `404` member not found.

Loan records are permanent. Removing a member does not delete their loans; they remain visible through `GET /copies/{copyId}/loans` (with the old `memberId`), while `GET /members/{memberId}/loans` for the removed member gives `404`.

## Error envelope

Every error response has this shape:

```json
{ "code": "VALIDATION_FAILED", "message": "Field 'title' must not be blank.", "field": "title" }
```

- `code`: short machine-readable string.
- `message`: readable sentence.
- `field`: the offending request field (or path parameter name), or `null` when no single field is to blame.

| Status | code | When |
|--------|------|------|
| 400 | `VALIDATION_FAILED` | A request field failed validation (`field` is set) |
| 400 | `MALFORMED_REQUEST` | Body missing or not valid JSON |
| 400 | `INVALID_PARAMETER` | A path value such as an id has the wrong type (`field` is the parameter name, e.g. `bookId`) |
| 404 | `NOT_FOUND` | Book, copy, member or reservation does not exist, or the route does not exist |
| 409 | `EMAIL_ALREADY_USED` | A member with that email exists (`field` is `email`) |
| 409 | `ISBN_ALREADY_USED` | A book with that ISBN exists (`field` is `isbn`) |
| 409 | `BOOK_HAS_COPIES` | Removing a book that has copies |
| 409 | `MEMBER_HAS_CHECKED_OUT_COPIES` | Removing a member who has copies checked out |
| 409 | `PAYMENT_EXCEEDS_BALANCE` | Recording a payment larger than the member's balance (`field` is `amount`) |
| 409 | `COPY_NOT_AVAILABLE` | Checking out a copy that is already checked out |
| 409 | `COPY_NOT_CHECKED_OUT` | Returning, renewing or reporting lost a copy that is not checked out |
| 409 | `LOAN_LIMIT_REACHED` | Checking out a copy to a member who already has their limit (5, 8 or 12 by type) of copies checked out (`field` is `memberId`) |
| 409 | `COPY_RETIRED` | Retiring, checking out, returning, renewing or reporting lost a retired copy |
| 409 | `COPY_HELD` | Checking out a copy that is held for another member (`field` is `memberId`) |
| 409 | `RENEWAL_LIMIT_REACHED` | Renewing a loan that was already renewed twice |
| 409 | `LOAN_OVERDUE` | Renewing an overdue loan |
| 409 | `MEMBER_HAS_OVERDUE_COPIES` | Checking out a copy to a member who has an overdue copy (`field` is `memberId`) |
| 409 | `MEMBER_FEE_LIMIT_REACHED` | Checking out a copy to a member whose balance is 5.00 or more (`field` is `memberId`) |
| 409 | `COPY_AVAILABLE` | Reserving a book that has an available copy |
| 409 | `ALREADY_RESERVED` | Member already has a reservation for the book (`field` is `memberId`) |
| 409 | `MEMBERSHIP_EXPIRED` | Checking out a copy to, or reserving a book for, a member whose membership has expired (`field` is `memberId`) |

Other framework-level failures use the same envelope too: `405` `METHOD_NOT_ALLOWED`, `415` `UNSUPPORTED_MEDIA_TYPE`, and `500` `INTERNAL_ERROR` for unexpected errors (all with `field` null).


