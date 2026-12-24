# Waiver history and closing a member account

Staff can see every waiver on a member's account. A member can only be removed once nothing is owed on the account.

## Business rules

- Staff can list a member's waivers, newest first. A member with no waivers gets an empty list, and waivers of other members never show up in it.
- A member who still owes money cannot be removed. Owing means a balance above 0.00, measured the way the member's `balance` is shown (fees minus payments minus waivers). The refusal changes nothing.
- A member with copies checked out is refused for those copies first, whatever their balance, as before.
- A member with no balance can be removed as before, including members who never had fees, payments or waivers.
- A member whose balance is brought to 0.00 by a payment or a waiver can be removed straight away.
- A removal and a payment or waiver for the same member can run at the same time. The result must be the same as if the two had run one after the other, in either order.
- A refused removal changes nothing: the member, their loans, payments, waivers and reservations stay as they were.

## API notes (agreed with frontend)

- GET /members/{memberId}/waivers: no body. The client gets `200` with an array of waivers, each with `id`, `memberId`, `amount`, `reason` and `waivedAt`, newest first (by `waivedAt`, then `id`, both descending). No waivers gives `[]`. Errors: `400` when `memberId` is not a number (`INVALID_PARAMETER`); `404` member not found.
- DELETE /members/{memberId}: success is unchanged (`204 No Content`). It is refused with `409` `MEMBER_HAS_BALANCE` (`field` is `memberId`) while the balance is above 0.00. `409` `MEMBER_HAS_CHECKED_OUT_COPIES` still comes first when it applies.
