# Tickets 2 and 3: facilitator notes

Checked against `library-work` (original HEAD `488ea0d`, read only, before the planted-bug history rewrite). Waivers do not exist in the repo: no waiver classes, no `/waivers` route, no `waiv` text. Tickets 2 and 3 assume the part 1 result (`POST /members/{memberId}/waivers`, waivers in the balance on both paths). Reset point for part 2 = the part 1 solution.

## ticket-2.md: Waiver history and closing a member account

**Existing places affected**

- Removal: `membership.service.MemberServiceImpl.remove` locks the member (`findByIdForUpdate`), runs the `List<MemberRemovalRule>`, and maps a data-integrity failure to the checked-out error. The only `MemberRemovalRule` is `catalog.service.NoCheckedOutCopiesRemovalRule`. Route: `LibraryController` `DELETE /members/{memberId}`, then `LibraryFacade.removeMember`.
- Balance, V1: `fees.service.MemberBalanceServiceImpl` (`LoanRepository.sumChargesByMemberId` minus `PaymentLedgerService.totalPaidBy`).
- Balance, V2: `fees.service.MemberBalanceServiceV2` (`loans.findHistoryByMemberId` plus `MemberBalanceCalculator`, i.e. `UnpaidFeesBalanceCalculator`). Chosen by `library.balance.v2-enabled`. Both need the waiver subtracted.
- Member response: `MemberBalanceResolver`; arithmetic in `MemberBalanceUtils.outstanding`.
- Locking: `RecordPaymentProcessor` (`memberService.getForUpdate`, line ~50), `LostCopyProcessor` (line ~44) and `CheckoutProcessor` (line ~111) take the same member row lock that removal uses. Part 1's waiver recording must take it too, or the removal race (rule 6) cannot hold.
- Listing to copy: `PaymentLedgerService.paymentsOf` -> `PaymentRepository.findByMemberIdOrderByPaidAtDescIdDesc`; `ListPaymentsProcessor`; `LibraryFacade.listPayments`; `PaymentConstants.MEMBER_PAYMENTS_PATH`; `LibraryController` around line 137.
- Docs that become wrong: `docs/api.md` (DELETE section "Only a member with no copies checked out can be removed", error table, member `balance` paragraph "A removed member has no balance", loan records paragraph); `README.md` line 9 (removal rule) and the balance bullets (line 45, "a removed member has no balance").
- Tests to extend: `MemberEditRemoveIntegrationTest`, `MemberServiceImplTest`; `PaymentConcurrencyIntegrationTest` is the pattern for the race case.

**Ambiguity and traps**

- Rule order: `List<MemberRemovalRule>` has no guaranteed order without `@Order`. Checked-out copies must still win, so a balance rule added as a second bean can come first. The ticket fixes the order; participants who skip this get it wrong.
- The balance must be read after the member lock, not before. A payment or waiver racing with removal is the case to test.
- Both balance paths must agree (flag on and off).
- The race rule is "as if one after the other, in either order". Tests must accept both outcomes, not pick one.
- Error message text is not specified; tests should check code, status and `field` only.
- Members removed before this change keep their data. No backfill needed.
- Waivers stay on record after removal (part 1); the waivers endpoint then gives 404 for the removed member.

## ticket-3.md: Member account statement

**Existing places affected**

- New route and flow, following the payments listing: `LibraryController`, `LibraryFacade`, a processor like `ListPaymentsProcessor`, and `MemberService.getRequired` for the 404 (same as payments and loan listings).
- Fee charges: `lending.model.Loan` fields `lateFee`, `replacementFee`, `lost`, `returnedAt`. Read through `LoanRepository.findHistoryByMemberId` (also used by V2). `LateFeeUtils.chargesOf` treats a null fee as nothing; a pre-feature loan with null `lateFee` therefore yields no charge. `LoanMapper` shows `0.00` for those in the loan history, so the statement and the loan list differ on how they show them.
- Payments: `fees.model.Payment` (`paidAt`, `amount`), `PaymentRepository.findByMemberIdOrderByPaidAtDescIdDesc`.
- Waivers: part 1 data (not in the repo).
- Balance: `MemberBalanceService.balanceOf` (V1 and V2, flag `library.balance.v2-enabled`), `MemberBalanceResolver`, `MemberBalanceUtils.outstanding`, `LateFeeUtils.exactScale`.
- Tests and helpers: `MemberBalanceIntegrationTest` and `MemberBalanceV2IntegrationTest` (flag copy), `PaymentV2IntegrationTest`, `LateFeeIntegrationTest`, `LostCopyIntegrationTest`. Late-fee cases need `MutableClock` / `MutableClockConfig` (test package `shared.clock`) to move time past a due date.

**Ambiguity and traps**

- Timestamps: loans, returns and holds are truncated to whole seconds (`truncatedTo(SECONDS)`), but `RecordPaymentProcessor` saves `clock.instant()` untruncated, and `docs/api.md` says all times are whole seconds. Part 1 decides how waivers are stamped. The same-time rule in the statement only shows up with a fixed test clock (ties) or mixed precision; check the part 1 choice matches payments.
- Same-time order (charges, then waivers, then payments) is stated in the ticket. It is what keeps the running balance non-negative when a return and a payment share an instant.
- A loan with both a late fee and a replacement fee should give two charge entries. Lost loans carry `lateFee` 0.00, so in practice they give one.
- Lost-copy charge is dated at the report time (`markLost` truncates `Instant.now(clock)`), not at a return.
- Removed or unknown member: 404 for the statement, same as `GET /members/{id}/loans`. A removed member's fees stay on their loans but are unreachable through this endpoint.
- The V1 and V2 balance paths must both reconcile to the statement. A common miss is a statement built only from the loans table, which ignores payments or waivers.
- Running balance is derived, not stored; the ticket requires no negative value and a final value equal to `balance`.
- Expected part 3 coverage: waiver and payment at the same instant, zero-fee loans, lost copy, removed member, both balance flags, reconciliation of the last entry with `balance`.
