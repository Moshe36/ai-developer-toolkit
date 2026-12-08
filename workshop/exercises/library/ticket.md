# Fee waivers for members

Staff sometimes need to forgive part or all of a member's fees, for example when a book was returned late because the library was closed. Let staff record a waiver with a reason, so the member's balance goes down without pretending money was paid.

## Business rules

- Staff can waive an amount of a member's outstanding balance. Every waiver needs a reason: a non-blank text of at most 200 characters.
- The waived amount must be greater than zero, have at most 2 decimal places, and cannot be more than the member's current balance. Anything else is rejected and nothing changes.
- A waiver lowers the member's balance exactly as a payment does. This applies everywhere the balance is used: member details and lists, the member summary, and the rule that blocks checkouts at a balance of 5.00 or more. A waiver that brings the balance below 5.00 unblocks the member immediately.
- Waivers are separate from payments: a waiver is never shown as a payment, and the payment history stays as it is today.
- A waiver records the time it was made, using the library's usual clock.
- Waivers are permanent: they cannot be edited or deleted, so a mistaken waiver is not corrected in place.
- Waivers can be made for members whose membership has expired, just like payments.
- Removing a member keeps their waivers on record, as is done for payments and loans.

## API notes (agreed with frontend)

- POST /members/{memberId}/waivers: client sends `amount` and `reason`; gets back the created waiver with `id`, `memberId`, `amount`, `reason` and `waivedAt`.
- GET /members/{memberId}/waivers: gets back the member's waivers, newest first, each with `id`, `memberId`, `amount`, `reason` and `waivedAt`; an empty list when there are none.
