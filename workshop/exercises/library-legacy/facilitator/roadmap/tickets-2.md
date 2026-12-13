# Product Roadmap: Tickets T13 to T24

## T13 Late fees on overdue returns

Goal: Librarians want overdue loans to carry a small cost so that lateness has a consequence. When an overdue copy is returned, a fee is recorded against the loan.

Business rules:
- The fee is 0.25 per full day overdue at the time of return, with a maximum of 10.00 per loan.
- A copy returned on time, or less than one full day late, has a fee of 0.
- The fee is shown on the loan record and never changes after the return.
- Loans still on loan show a fee of null.
- Existing loans returned before this feature have a fee of 0.

## T14 Member outstanding balance

Goal: Staff need to see how much a member owes in unpaid late fees. Members expose a running balance.

Business rules:
- A member's balance is the sum of the fees on their loans that have not been paid.
- Member responses include the balance, which is 0 for members with no fees.
- Fees are unaffected by the member's other loans.
- A member with a removed account no longer has a balance, but their loan records keep their fees.

## T15 Record fee payments

Goal: Staff can record that a member has paid some or all of their late fees, so balances go down.

Business rules:
- A payment has a member, a positive amount and a time (from the system clock).
- A payment cannot be larger than the member's current balance (409 on overpayment).
- A zero or negative amount is rejected as a validation error.
- A member's payment history can be listed, newest first.
- A payment cannot be deleted or edited; a mistake is not corrected in place.

## T16 Block borrowing above a fee limit

Goal: The library does not want to keep lending to members who owe a lot. Checkout is refused when the balance is too high.

Business rules:
- A member whose balance is 5.00 or more cannot check out a copy (409, with a distinct error code naming the balance as the cause).
- A balance below 5.00 does not block.
- The member's blocked flag is true if they are blocked for overdue copies or for fees.
- Paying down the balance below the limit unblocks the member immediately.
- Returning and renewing are not affected by this rule.

## T17 Lost copies

Goal: When a borrower reports a copy lost, the library wants to record it and charge for it, instead of leaving it forever overdue.

Business rules:
- Only a checked-out copy can be marked lost; otherwise 409.
- A lost copy leaves circulation as retired and the loan is closed with a lost marker, and it no longer counts towards the member's loan limit or overdue block.
- The member is charged a replacement fee of 15.00, added to their balance.
- Lost loans are visible in loan history, flagged as lost.
- A lost copy does not pass to the reservation queue; the next member keeps waiting.

## T18 Member loan summary

Goal: Staff want a quick view of a member's current standing without reading the whole history.

Business rules:
- For a member, the summary shows the number of copies currently on loan, how many are overdue, the number of reservations waiting, and the balance.
- The summary also shows how many loans remain before the loan limit.
- Removed or unknown members give 404.
- Numbers reflect the current state at the time of the request.

## T19 Popular books report

Goal: Collection managers want to know which titles are borrowed most, to decide what to buy.

Business rules:
- The report lists books ordered by the number of loans started in a given date range, highest first.
- The range is given by a start and an end date; both are optional and default to the last 30 days.
- A start date after the end date is a validation error.
- Each row shows the book, its loan count and its number of reservations currently waiting.
- Books with no loans in the range are left out.
- Ties are ordered by title.

## T20 Reservation pickup notice for staff

Goal: Staff want to see which held copies are waiting at the desk and when the holds run out, so they can shelve them properly.

Business rules:
- There is a list of all copies currently held, showing the book, copy, member and the hold expiry.
- The list is ordered by soonest expiry.
- Holds that have already expired are applied first, so they do not appear.
- When nothing is held, the list is empty.

## T21 Copy condition notes

Goal: Staff want to record the physical condition of a copy when it is returned, so damage can be traced to a loan.

Business rules:
- A return may optionally include a condition: GOOD, WORN or DAMAGED. Default is GOOD.
- The condition is stored on the loan record and shown in loan history.
- A copy's current condition is that of its last return, and new copies are GOOD.
- A DAMAGED return does not retire the copy automatically, but staff can see it in a damaged-copies list.
- An unknown condition value is a validation error.

## T22 Reserve for a specific edition

Goal: Members may care about a particular edition, not just the title. Reservations can be limited to copies of a given publication year.

Business rules:
- Books that share a title and author but differ in ISBN or year are treated as separate books, as today.
- A reservation request can optionally name a book that is a different edition of the one requested; this is rejected if the title and author differ.
- The existing rule still applies: a reservation is only possible when no copy of the requested book is available.
- A reservation response shows when another edition has an available copy, as an informational hint.
- Existing reservations are unchanged.

## T23 Extend the maximum loan period for some members

Goal: The library wants a staff or senior-reader membership with different limits. Members get a type that controls their loan limit.

Business rules:
- A member has a type: STANDARD (default), SENIOR or STAFF.
- Loan limits are 5 for STANDARD, 8 for SENIOR and 12 for STAFF.
- Type is optional on create and edit; omitting it on edit resets it to STANDARD.
- An unknown type is a validation error.
- Lowering a member's type does not affect loans already open; it only matters for new checkouts.
- Member responses show the type.

## T24 Membership expiry

Goal: Memberships should last a limited time so the library can keep its member list current.

Business rules:
- A member has an expiry date, one year after creation by default; it can optionally be given on create and edit, and must be in the future.
- A member whose membership has expired cannot check out copies or make reservations (409, a distinct error code).
- Returns, renewals and payments still work for expired members.
- The blocked flag is true for an expired membership too.
- Editing the member with a future expiry date reactivates them.
- Member responses show the expiry date.
