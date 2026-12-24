# Fee waivers for members

## Observed behaviour

- Staff cannot forgive fees. A member's balance goes down only through a payment (`POST /members/{memberId}/payments`).
- There is no waiver endpoint, and nothing records why a fee was reduced.

## Expected behaviour

- Staff can forgive part or all of a member's outstanding fees and record why, so the member's balance goes down without any payment being recorded.
- A waiver has an amount and a reason. The amount must be greater than zero and have at most two decimal places.
- The reason is required: it cannot be missing or blank, and it can be at most 200 characters long once leading and trailing spaces are removed.
- A waiver cannot be larger than the member's current balance. A member with no balance cannot receive a waiver, and a waiver for a member that does not exist is refused.
- A waiver lowers the member's balance by its amount, exactly like a payment does, but it is never counted or shown as money paid. Payments and their totals stay as they were.
- A waiver is stamped with the time it was recorded, taken from the application clock as payment times are.
- Waivers are permanent. They cannot be edited or deleted, and they stay on record if the member is removed.
- Two waivers, or a waiver and a payment, recorded at the same moment for the same member must never together exceed what the member owes.
- A waiver counts wherever the balance is used, so a member whose balance falls below the fee limit because of a waiver can borrow again straight away.

## API contract

### POST /members/{memberId}/waivers

Request:

```json
{ "amount": 2.50, "reason": "Service disruption" }
```

- `amount`: decimal, up to two decimal places.
- `reason`: text.

Response: the created waiver, with `id`, `memberId`, `amount`, `reason` and `waivedAt`.

Errors:

- `404`: the member does not exist (docs: unknown members give `404`).
- Refused waivers (amount, reason and balance rules above): status and error code not stated, see open questions.
- Error responses use the envelope in `docs/api.md` (`code`, `message`, `field`).

### Balance on other endpoints

`balance` on every member response (`GET /members`, `GET /members/{memberId}`, `GET /members/{memberId}/summary`, and the other member responses in `docs/api.md`) is the fees minus the payments minus the waivers. The rules in `docs/api.md` apply to that balance: checkout is refused with `409 MEMBER_FEE_LIMIT_REACHED` at a balance of 5.00 or more, `blocked` is `true` while the balance is 5.00 or more, and a payment larger than the balance is refused with `409 PAYMENT_EXCEEDS_BALANCE`.

## Open questions

1. Which success status code does the created waiver return? The ticket does not say.
2. Which status code and error code does a refused waiver return? The ticket does not say.
3. Should `waivedAt` be truncated to whole seconds, as loan times are (`docs/api.md`), or kept as the clock gives it? The ticket does not say.
