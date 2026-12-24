# Fee waivers for members

Staff can forgive part or all of a member's outstanding fees and record why, so the member's balance goes down without any payment being recorded.

## Business rules

- A waiver has an amount and a reason. The amount must be greater than zero and have at most two decimal places.
- The reason is required: it cannot be missing or blank, and it can be at most 200 characters long once leading and trailing spaces are removed.
- A waiver cannot be larger than the member's current balance. A member with no balance cannot receive a waiver, and a waiver for a member that does not exist is refused.
- A waiver lowers the member's balance by its amount, exactly like a payment does, but it is never counted or shown as money paid. Payments and their totals stay as they were.
- A waiver is stamped with the time it was recorded.
- Waivers are permanent. They cannot be edited or deleted, and they stay on record if the member is removed.
- Two waivers, or a waiver and a payment, recorded at the same moment for the same member must never together exceed what the member owes.
- A waiver counts wherever the balance is used, so a member whose balance falls below the fee limit because of a waiver can borrow again straight away.

## API notes (agreed with frontend)

- POST /members/{memberId}/waivers: the client sends `amount` (decimal, up to two decimals) and `reason` (text); it gets back the created waiver with `id`, `memberId`, `amount`, `reason` and `waivedAt`.
