# Member account statement

## Observed behaviour

- There is no statement. Fee charges appear only on loan records (`lateFee` and `replacementFee` on `GET /members/{memberId}/loans` and `GET /copies/{copyId}/loans`), payments only on `GET /members/{memberId}/payments`, and the balance only as one number on the member.
- Nothing lists a member's charges, waivers and payments together in the order they happened, or shows the balance after each entry.

## Expected behaviour

- The statement lists the member's fee charges, payments and waivers in the order they happened. Each entry has its time, a positive amount and the running balance after it.
- Each non-zero late fee and each non-zero replacement fee on the member's loans is one fee charge, dated at the loan's return time (for a lost copy, the time it was reported). On-time returns, copies still on loan and loans with no fee do not appear.
- Waivers are listed as waivers, with their reason, and never as payments. Payments are listed as payments, as before.
- Entries at the same time are listed fee charges first, then waivers, then payments; within each group, by ascending id.
- The running balance is never negative. The balance at the end of the statement equals the member's `balance`, whichever balance calculation is in use.
- Reading the statement changes nothing: no loan, payment or waiver is added, changed or removed.
- A member with nothing on the account gets an empty list and a balance of 0.00.
- A member who does not exist, or has been removed, gets `404`.

## API contract

### GET /members/{memberId}/statement

Request: no body.

Response `200 OK`:

```json
{ "memberId": 1, "balance": 0.75, "entries": [
  { "type": "REPLACEMENT_FEE", "at": "2026-12-01T10:00:00Z", "amount": 15.00, "loanId": 7, "reason": null, "runningBalance": 15.00 },
  { "type": "WAIVER", "at": "2026-12-02T09:30:00Z", "amount": 10.00, "loanId": null, "reason": "Library closed for renovation", "runningBalance": 5.00 },
  { "type": "PAYMENT", "at": "2026-12-03T08:51:55Z", "amount": 4.25, "loanId": null, "reason": null, "runningBalance": 0.75 } ] }
```

- `memberId`, `balance` (as on the member object) and `entries`, in the order given above.
- Each entry has `type`, `at` (the time, UTC ISO-8601), `amount` (positive), `loanId`, `reason` and `runningBalance`.
- `type` is `LATE_FEE`, `REPLACEMENT_FEE`, `WAIVER` or `PAYMENT`. `loanId` is set on fee charges only, `reason` on waivers only.
- A fee charge's `amount` is the loan's `lateFee` or `replacementFee` (`docs/api.md`).

Errors:

- `400` `INVALID_PARAMETER` when `memberId` is not a number (`field` `memberId`).
- `404` member not found or removed.

## Open questions

None.
