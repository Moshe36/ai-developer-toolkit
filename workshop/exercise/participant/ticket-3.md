# Member account statement

Staff can print a member's account statement: every fee, payment and waiver in the order they happened, ending with the balance the member sees.

## Business rules

- The statement lists the member's fee charges, payments and waivers in the order they happened. Each entry has its time, a positive amount and the running balance after it.
- Each non-zero late fee and each non-zero replacement fee on the member's loans is one fee charge, dated at the loan's return time (for a lost copy, the time it was reported). On-time returns, copies still on loan and loans with no fee do not appear.
- Waivers are listed as waivers, with their reason, and never as payments. Payments are listed as payments, as before.
- Entries at the same time are listed fee charges first, then waivers, then payments; within each group, by ascending id.
- The running balance is never negative. The balance at the end of the statement equals the member's `balance`, whichever balance calculation is in use.
- Reading the statement changes nothing: no loan, payment or waiver is added, changed or removed.
- A member with nothing on the account gets an empty list and a balance of 0.00.
- A member who does not exist, or has been removed, gets `404`.

## API notes (agreed with frontend)

- GET /members/{memberId}/statement: no body. The client gets `200` with `memberId`, `balance` and `entries`, for example:
  ```json
  { "memberId": 1, "balance": 0.75, "entries": [
    { "type": "REPLACEMENT_FEE", "at": "2026-12-01T10:00:00Z", "amount": 15.00, "loanId": 7, "reason": null, "runningBalance": 15.00 },
    { "type": "WAIVER", "at": "2026-12-02T09:30:00Z", "amount": 10.00, "loanId": null, "reason": "Library closed for renovation", "runningBalance": 5.00 },
    { "type": "PAYMENT", "at": "2026-12-03T08:51:55Z", "amount": 4.25, "loanId": null, "reason": null, "runningBalance": 0.75 } ] }
  ```
  `type` is `LATE_FEE`, `REPLACEMENT_FEE`, `WAIVER` or `PAYMENT`. `loanId` is set on fee charges only, `reason` on waivers only. Errors: `400` when `memberId` is not a number (`INVALID_PARAMETER`); `404` member not found or removed.
