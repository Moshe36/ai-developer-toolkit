| Check | Verdict | Reason |
|---|---|---|
| check_01 | fair | The balance is derived from loan fees minus payments in `MemberBalanceServiceImpl` and its V2 twin, so a waiver has to be added to both. The response fields come from the ticket's API notes and any 2xx is accepted. |
| check_02 | fair | `RecordPaymentProcessor` and the README rule that time comes only from the `Clock` bean point to the clock. The existing tests swap the clock the same way, and `waivedAt` is an ISO instant like `paidAt`. |
| check_03 | fair | `docs/api.md` says the member list and the summary use the same `balance` as the member object. The ticket says a waiver counts wherever the balance is used, so all three read paths follow from it. |
| check_04 | fair | The ticket says a waiver is never shown as money paid and that payments and their totals stay as they were. The payment ledger and `ListPaymentsProcessor` are the obvious place where a waiver stored as a payment would leak. |
| check_05 | fair | The ticket says "cannot be larger" (so equal is allowed) and that a member with no balance cannot receive one. `RecordPaymentProcessor` and the strict `exceeds` in `MemberBalanceUtils` show the boundary. |
| check_06 | fair | Restates the "not larger than the current balance" rule. Refusal is asserted only as 4xx plus an unchanged balance, and the earlier waiver must be counted. |
| check_07 | fair | The ticket sentence is explicit. A member with no fees has balance 0.00 per the docs, and only 4xx is asserted. |
| check_08 | fair | The ticket says an unknown member is refused. README line 70 and `docs/api.md` both give 404 for unknown members, and the payments route on the same path prefix follows it. |
| check_09 | fair | "Greater than zero" is in the ticket and mirrors `PaymentAmountRule` for payments. Only 4xx is asserted. |
| check_10 | fair | A waiver has an amount, so a missing or null one has to be refused. The docs list "missing" as a validation error on payments, and only 4xx is asserted. |
| check_11 | fair | "At most two decimal places" is explicit and matches the payments precision rule. The values used (0.001, 1.005, 2.999, 3.141) are unambiguously over-precise. |
| check_12 | fair | The ticket says the reason cannot be missing. Missing and null are both refused with 4xx. |
| check_13 | fair | The ticket says the reason cannot be blank. Empty and spaces-only are refused with 4xx. |
| check_14 | fair | Both 201-character cases (raw and padded) exceed the limit on any reading of "at most 200 after trimming". |
| check_15 | fair | "At most 200 characters" includes exactly 200, so acceptance is required. |
| check_16 | fair | The ticket explicitly says the limit applies once leading and trailing spaces are removed. Only acceptance and the balance are asserted, not the stored text. |
| check_17 | fair | The last ticket rule says a waiver counts everywhere, and the docs fix the 5.00 fee limit. `BalanceThresholdFeeBlockRule` and `CheckoutProcessor` read the balance, so a waiver has to be visible to them. |
| check_18 | fair | The docs say `blocked` is true at a balance of 5.00 or more. So 5.00 stays blocked and 4.99 does not, through `MemberBlockedResolver`. |
| check_19 | fair | The docs say a payment cannot exceed the member's current `balance`, and a waiver lowers it. So the payment limit must account for waivers, and only 4xx is asserted. |
| check_20 | fair | The current balance is fees minus payments, so a waiver after a payment must be limited by the remainder, not by the fees alone. |
| check_21 | fair | Sequential waivers must each be checked against the balance left by the earlier ones. This follows directly from the rules. |
| check_22 | fair | The ticket names the simultaneous case. `RecordPaymentProcessor` locks the member through `getForUpdate`, and `PaymentConcurrencyIntegrationTest` demands the same for payments. Exactly one of four racing 10.00 waivers against 15.00 can succeed, with 4xx for the rest. |
| check_23 | fair | The ticket explicitly names the waiver-and-payment collision. Both must serialise on the same member lock, and only one of the 10.00 requests against 14.00 can succeed, with 4xx for the rest. |
| check_24 | fair | The ticket says waivers stay on record if the member is removed. The README says payments stay after removal, and `MemberServiceImpl.remove` deletes the member row, so a foreign key would block it. The lost copy is retired, so removal returns the documented 204. |
| check_25 | fair | Return and lost listeners (`MemberBalanceIntegrityListener`, `LostCopyIntegrityListener`) re-read the balance, so any change there is the path. The fee amounts (0.25 per full day, 15.00) are documented, and the arithmetic works out to 1.00 and then 15.00. |
