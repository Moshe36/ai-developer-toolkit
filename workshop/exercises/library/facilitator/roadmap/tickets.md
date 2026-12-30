# Product Roadmap

Twelve small tickets, in build order.

## T01 Book details: ISBN and publication year

Goal: Librarians want to tell apart different editions of a book. Books can carry an optional ISBN and publication year.

- ISBN is optional; when given it must be a valid 10- or 13-digit ISBN (hyphens and spaces are ignored).
- Publication year is optional; when given it must be a four-digit year not in the future.
- An invalid value gives a validation error naming the offending field.
- Two books may not share the same ISBN; a duplicate gives a `409` conflict.
- Existing books without these values keep working unchanged.

## T02 Search books

Goal: Members and staff need to find a book without scrolling the full list. The book list can be filtered by text.

- A search term matches against title and author, ignoring upper/lower case.
- A partial word matches (e.g. "herb" finds "Frank Herbert").
- No search term returns all books, as today.
- A search with no matches returns an empty list, not an error.

## T03 Edit and remove books and members

Goal: Staff make typos and sometimes need to clean up records. They can correct a book or member and remove ones that are no longer needed.

- Editing follows the same validation rules as creating, including unique email for members.
- Editing a member's email to one used by another member gives `409`; keeping their own email is fine.
- A book can only be removed when it has no copies.
- A member can only be removed when they have no copies checked out.
- Removing or editing something that does not exist gives `404`.

## T04 Retire a copy

Goal: Copies get lost or damaged. Staff can take a copy out of circulation while keeping its history.

- A copy can be marked as retired only when it is available.
- A retired copy cannot be checked out and cannot be returned.
- Retired copies are shown in the copy list with a retired status, and can be filtered out.
- Retiring an already retired copy gives `409`.

## T05 Due dates on checkout

Goal: The library wants borrowers to know when to bring things back. Every checkout gets a due date.

- The default loan period is 14 days from the checkout time.
- A checkout may optionally request a shorter or longer period, between 1 and 28 days.
- The due date is shown on the checked-out copy and cleared on return.
- A period outside the allowed range is a validation error.

## T06 Overdue report

Goal: Staff want to see which copies are late so they can chase them up.

- A list shows all checked-out copies whose due date has passed.
- Each entry shows the book, the copy, the member, the due date and how many full days overdue it is.
- Results are ordered with the most overdue first.
- Copies that are on time are never included.
- Overdue is judged against the current time of the system clock.

## T07 Loan history

Goal: Staff and members want to know who borrowed what and when. Every checkout and return is kept as a permanent record.

- Each record shows the copy, the member, the checkout time, the due date and the return time (empty while still on loan).
- History can be listed per member and per copy, newest first.
- Returning a copy completes its open record rather than creating a new one.
- Retired copies and their history remain viewable.

## T08 Loan limit per member

Goal: To keep stock fair, no one member can hoard copies.

- A member may have at most 5 copies checked out at once.
- A checkout that would exceed the limit fails with `409` and a clear, specific error code.
- Returning a copy frees up a slot immediately.
- The limit applies only to copies currently on loan, not to past loans.

## T09 Renew a loan

Goal: Members who need more time should be able to extend a loan instead of returning and re-borrowing.

- Only a checked-out copy can be renewed; otherwise `409`.
- A renewal extends the due date by 14 days from the current due date.
- A loan can be renewed at most twice.
- An overdue loan cannot be renewed.
- The number of renewals so far is shown on the copy.

## T10 Block borrowing for members with overdue items

Goal: Members who have not returned late items should not take out more.

- A member with at least one overdue copy cannot check out another copy; the request fails with `409` and a specific error code.
- Once all overdue copies are returned, the member can borrow again.
- Copies that are on loan but not yet due do not block borrowing.
- The member's details show whether they are currently blocked.

## T11 Reserve a book

Goal: When every copy of a popular book is out, members want to queue for the next one.

- A member can reserve a book only when none of its copies are currently available.
- A member can have only one active reservation per book.
- Reservations form a first-come, first-served queue per book.
- A member can cancel their own reservation, and the queue closes up.
- A member may see their position in the queue.

## T12 Hold returned copies for reservations

Goal: Make reservations meaningful: a returned copy goes to the first person waiting, not to whoever grabs it first.

- When a copy is returned and a reservation exists, the copy becomes held for the first member in the queue instead of available.
- A held copy can be checked out only by that member; anyone else gets `409`.
- The hold lasts 3 days; after that the reservation expires and the copy goes to the next in the queue, or becomes available if there is none.
- Checking out the held copy fulfils and closes the reservation.
- A held copy is shown with its own status and the member it is held for.
