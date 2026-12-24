# Hidden checks, part 2 (waiver history and closing a member account)

Companion to `HiddenChecksPart2Test.java`. Each check names the rule from `participant/ticket-2.md` (or `ticket.md` where part 1 is needed) it targets, and why the check is fair: the ticket or `docs/api.md` states the behaviour, and the check only uses documented routes.

Racy checks (16, 17) assert an outcome that holds for every interleaving, not a specific order.

Ticket 2 intentionally supersedes part 1 `check_24`: a member who still owes 12.00 after a waiver can no longer be removed. Once part 2 is applied, the scorer excludes the part 1 `superseded-by-part2` tag (for Maven Surefire: `-DexcludedGroups=superseded-by-part2`). Part 2 `check_08` covers refusal after a partial waiver and payment; `check_07` also checks the error code and unchanged balance.

Baseline after part 1: `regression` checks `check_10`–`check_13` pass; `new-behaviour` checks `check_01`–`check_09` and `check_14`–`check_17` fail. At `ex-start`, five checks pass: `check_06` and `check_10`–`check_13`. The apparent `check_06` pass is a missing-route 404, not evidence that waiver listing works: after part 1 adds the POST-only path, the GET returns 405. It is therefore tagged according to the actual part 2 baseline, after part 1.

## check_01: waiver list shape
- **Rule:** `GET /members/{memberId}/waivers` returns each waiver with `id`, `memberId`, `amount`, `reason` and `waivedAt` (ticket-2 API notes).
- **Why fair:** The field list is stated verbatim. The waiver itself is created with the part 1 `POST` format, so the only new thing asserted is the list envelope.

## check_02: empty list and payments are not waivers
- **Rule:** No waivers gives `[]`. Waivers are never counted or shown as payments (ticket-2 business rules and ticket.md rule on payments).
- **Why fair:** "No waivers gives `[]`" is stated. The list is for waivers only, and a payment on the same member must not appear in it. The payment is a documented `POST /members/{memberId}/payments` call with 3.00 against a 15.00 balance.

## check_03: ordering by waivedAt, then id
- **Rule:** Newest first by `waivedAt`, then `id`, both descending (ticket-2 API notes).
- **Why fair:** The ordering is spelled out. The clock is the `Clock` bean, which ticket.md says stamps waivers. The check reads the created IDs and expects the two newest waivers in descending ID order, followed by the older waiver, without assuming ID allocation follows creation order.

## check_04: a member's list only holds their own waivers
- **Rule:** "Waivers of other members never show up in it" (ticket-2 business rules).
- **Why fair:** Stated directly. Two members with different waivers make a cross-leak visible.

## check_05: non-numeric memberId
- **Rule:** `400` when `memberId` is not a number, code `INVALID_PARAMETER` (ticket-2 API notes).
- **Why fair:** Code is named in the ticket. The `field` value `memberId` comes from the `docs/api.md` error envelope rule that `field` is the path parameter name.

## check_06: unknown member
- **Rule:** `404` member not found (ticket-2 API notes).
- **Why fair:** Stated. The id used is one that was never created in this test.

## check_07: owing money blocks removal, with the code and field
- **Rule:** `DELETE /members/{memberId}` is refused with `409 MEMBER_HAS_BALANCE`, `field` `memberId`, while the balance is above 0.00. The refusal changes nothing (ticket-2 API notes and business rules).
- **Why fair:** Status, code and field are all in the ticket. The balance of 15.00 comes from the documented lost-copy fee.

## check_08: a refused removal changes nothing
- **Rule:** "A refused removal changes nothing: the member, their loans, payments, waivers and reservations stay as they were" (ticket-2 business rules).
- **Why fair:** The rule lists what must stay. The check reads balance, payments, waivers and loans back through documented GET routes (`/members/{id}`, `/payments`, `/loans`, and the waiver list). It does not assert anything about the deleted member's records beyond that.

## check_09: reservations survive a refused removal
- **Rule:** Same rule as check_08, for reservations (ticket-2 business rules, "reservations stay as they were").
- **Why fair:** The reservation is created with the documented `POST /books/{bookId}/reservations` (the copy is checked out to another member, so `COPY_AVAILABLE` does not apply, and the member's balance does not block reservations per `docs/api.md`). The position is read back with the documented `GET /books/{bookId}/reservations/{memberId}`.

## check_10: checked-out copies are refused first, even with a balance
- **Rule:** "A member with copies checked out is refused for those copies first, whatever their balance, as before" (ticket-2 business rules, `409 MEMBER_HAS_CHECKED_OUT_COPIES` precedence in API notes).
- **Why fair:** Precedence and the code are stated. The setup uses only documented checkout and lost-report calls. The member is left with one copy on loan and a balance of 15.00, so the order of the two checks is what is tested.

## check_11: checked-out copies are refused even at zero balance
- **Rule:** Same precedence rule, with no balance at all.
- **Why fair:** "Whatever their balance" is stated. The code is documented in `docs/api.md` for `DELETE /members/{memberId}`.

## check_12: a member with no history is removed
- **Rule:** "A member with no balance can be removed as before, including members who never had fees, payments or waivers" (ticket-2 business rules).
- **Why fair:** Stated directly. Removal returns 204 and the member then returns 404 on GET, which is the existing behaviour.

## check_13: a balance cleared by payment allows removal
- **Rule:** "A member whose balance is brought to 0.00 by a payment ... can be removed straight away" (ticket-2 business rules).
- **Why fair:** Stated. A payment of exactly the balance is allowed by the documented payment rule (not above the balance).

## check_14: a balance cleared by waiver allows removal, and the waiver list then 404s
- **Rule:** Waiver-cleared balance allows removal (ticket-2 business rules). Removed member gives `404` on the waiver list (ticket-2 API notes, "404 member not found").
- **Why fair:** The removal part is stated. The 404 on the list follows from "404 member not found" applied to a removed member, the same rule `docs/api.md` uses for removed members in the summary route. This is the only check that depends on that reading.

## check_15: boundary at 0.01
- **Rule:** Removal is refused "while the balance is above 0.00" (ticket-2 API notes), so 0.01 blocks and 0.00 allows.
- **Why fair:** The threshold is stated exactly. The amounts (14.99 waived, then 0.01 waived) are valid waivers under the part 1 rules.

## check_16: racing removal and waiver
- **Rule:** "A removal and a payment or waiver for the same member can run at the same time. The result must be the same as if the two had run one after the other, in either order" (ticket-2 business rules).
- **Why fair:** The check does not depend on which request wins. It asserts that the waiver of the whole 15.00 is always accepted, the removal is either 204 (then the member is gone) or 409 (then the balance is 0.00 and the member exists). Both are the only outcomes possible in a serial run in either order, so the check is deterministic in outcome.

## check_17: racing removal and payment
- **Rule:** Same concurrency rule as check_16, with a payment.
- **Why fair:** Same reasoning as check_16. A payment of the whole 15.00 is always accepted, and the removal outcome is one of the two serial outcomes.
