# Fine waiver by staff

## Goal

Staff sometimes need to forgive part or all of a member's outstanding fees, for example when a late return was caused by a library closure or a lost copy turns up. Today the only way to reduce a balance is for the member to pay, so we need a way to record a waiver that lowers the balance without any money being received.

## Business rules

- Staff can waive an amount of a member's fees, together with a required short reason (non-blank, at most 200 characters).
- The waived amount must be positive, have at most 2 decimal places, and cannot be more than the member's current balance.
- A waiver lowers the member's balance exactly as a payment would, so it can unblock a member whose balance was 5.00 or more, and the member's summary shows the lowered balance.
- A waiver is not a payment: it must not appear in the member's payment history, and money-received figures must not include it.
- Waivers are permanent, like payments: they cannot be edited or deleted. A mistaken waiver is not corrected in place.
- Each waiver records the member, the amount, the reason and the time it was made (taken from the same clock as everything else).
- Staff can list a member's waivers, newest first. A member with no waivers has an empty list.
- Waivers work for members whose membership has expired, just as payments do.
- Waiving fees for a member that does not exist, or has been removed, is not possible. Removing a member keeps their waiver records, as with payments and loans.
- Loan records and late or replacement fees are not changed by a waiver; only the member's balance is affected.
