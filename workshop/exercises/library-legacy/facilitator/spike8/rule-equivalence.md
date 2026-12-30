# Rule equivalence (builder): library

Compared in substance with the Spike 6 ticket "Fee waivers for members".

| Spike 6 rule | Spike 8 ticket | Verdict |
|---|---|---|
| Reason non-blank, at most 200 chars | Rule 2 | match |
| Amount > 0, at most 2 decimals, at most the balance; else rejected, nothing changes | Rules 1, 3 | match |
| Lowers the balance exactly as a payment does, everywhere the balance is used, unblocks below 5.00 | Rules 4, 8 | match without the list of places (intended); "can borrow again" keeps one consequence |
| Never shown as a payment, payment history unchanged | Rule 4 | match |
| Records the time with the usual clock | Rule 5 | match |
| Permanent, no edit or delete | Rule 6 | match |
| Allowed for members whose membership has expired, like payments | - | omitted. This is one of the touchpoints Spike 6 finding 7 named, and `expired` is on the denylist. "No other refusals" plus "exactly like a payment" still covers it. Ruling: not a missing rule, no rerun |
| Kept on record when the member is removed | Rule 6 | match (a touchpoint the gate does not catch, since `removed` is plain wording) |

Extras: a member with no balance and a member that does not exist are refused (Rule 3); concurrent waivers or payments must not exceed what is owed (Rule 7).

Drift: no `GET /members/{memberId}/waivers` operation, so waivers can only be seen through the POST response and the balance. "Permanent" and "kept on record" cannot be seen through the API unless `docs/api.md` shows them.

Result: no rerun.
