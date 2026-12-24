# Waiver history and closing a member account

## Observed behaviour

- `DELETE /members/{memberId}` refuses only members with copies checked out (`409 MEMBER_HAS_CHECKED_OUT_COPIES`). A member who still owes money is removed today, and a removed member has no balance (`docs/api.md`).
- Waivers can be recorded (ticket.md), but no endpoint lists them.

## Expected behaviour

- Staff can list a member's waivers, newest first. A member with no waivers gets an empty list, and waivers of other members never show up in it.
- A member who still owes money cannot be removed. Owing means a balance above 0.00, measured the way the member's `balance` is shown (fees minus payments minus waivers). The refusal changes nothing.
- A member with copies checked out is refused for those copies first, whatever their balance, as before.
- A member with no balance can be removed as before, including members who never had fees, payments or waivers.
- A member whose balance is brought to 0.00 by a payment or a waiver can be removed straight away.
- A removal and a payment or waiver for the same member can run at the same time. The result must be the same as if the two had run one after the other, in either order.
- A refused removal changes nothing: the member, their loans, payments, waivers and reservations stay as they were.

## API contract

### GET /members/{memberId}/waivers

Request: no body.

Response `200 OK`: an array of waivers, each with `id`, `memberId`, `amount`, `reason` and `waivedAt`, newest first (by `waivedAt`, then `id`, both descending). No waivers gives `[]`.

Errors:

- `400` `INVALID_PARAMETER` when `memberId` is not a number (`field` `memberId`).
- `404` member not found, including a member that has been removed.

### DELETE /members/{memberId}

Request: no body.

Response `204 No Content` with an empty body, as before.

Errors:

- `400` `INVALID_PARAMETER` when `memberId` is not a number (`field` `memberId`).
- `404` member not found.
- `409` `MEMBER_HAS_CHECKED_OUT_COPIES`, as before. It comes first whenever it applies.
- `409` `MEMBER_HAS_BALANCE` (`field` `memberId`) while the balance is above 0.00.

## Open questions

1. The wording of error messages is not specified. Only status, code and `field` are.
