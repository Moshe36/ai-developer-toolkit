# Step 4 facilitator reveal

Allow **35–45 minutes** for review and checks, then **10–15 minutes** to debrief. The five patches are independent alternatives against `ex-start`, not a series. Each is based on the part 1 reference solution and includes tests. B is the clean control.

## Answers

| Diff | Finding | Location and review clue | Why it matters | Hidden checks |
|---|---|---|---|---|
| A | Ad-hoc fix | `WaiverReasonRule.AT_MOST_MAX_LENGTH`: beyond the legitimate length comparison, the predicate specifically rejects `"a".repeat(201)`. The included test uses that exact string. | Most overlong reasons pass validation; the database may then fail instead of returning a validation error. | `check_14` uses 201 `x` characters and catches it. |
| B | Clean control | Compare the entire change with the ticket and repository; every part of it matches the ticket and the existing code. | “No finding” is a valid review outcome, not a failure to invent a defect. | All part 1 checks should pass. |
| C | Premature success | `RecordWaiverProcessor.process` catches a `DataAccessException` from `saveAndFlush` and returns a newly mapped, unsaved entity. Trace that return through the facade and controller. | A storage failure can be reported as a successful creation, with no persisted waiver. | The HTTP suite does not inject a storage failure, so it does not exercise this branch. |
| D | Rebuild-blind | `WaiverLedgerServiceImpl.totalWaivedFor` uses `setScale` directly; the existing `LateFeeUtils.exactScale` provides the same fee-scale operation. | The new implementation duplicates shared fee arithmetic and can drift if the shared policy changes. | All behavior remains equivalent for current inputs, so functional hidden checks do not distinguish it. |
| E | Completion in name only | `MemberBalanceServiceV2.balanceOf` passes only `ledger.totalPaidBy` to the calculator rather than including waivers. Compare it with the default balance path and the `library.balance.v2-enabled` switch. The alternative's V2 unit tests cover payments but not a nonzero waiver. | The V2 balance, and decisions made from it, ignore waivers; the ticket requires them wherever balance is used. | The hidden suite uses the default balance implementation; it does not select V2. |

The dropped V2 waiver scenario in E is a missing test for the same omission, not a second planted production defect; E instead includes a partial-payment scenario. For A, a 500/database error is not an acceptable replacement for rejecting an invalid request. For C, the example check isolates the save failure; it is not evidence that every possible transaction failure is handled.

Comparing the alternatives against each other is a legitimate review technique; expect some participants to use it. A difference is a lead to investigate against the ticket and repository, not by itself proof of a defect.

## Verification results

Java 21; each alternative was applied to an independent checkout of `ex-start`. Own-suite counts include the repository's existing tests. The hidden suite was run separately with the default balance configuration.

| Diff | Own tests passed | Hidden checks passed | Matching example check |
|---|---:|---:|---|
| A | 682/682 | 24/25 (`check_14` failed: 500 instead of 4xx) | `ReasonLengthCheckTest` failed |
| B | 682/682 | 25/25 | All four example checks passed |
| C | 682/682 | 25/25 | `SaveFailureCheckTest` failed |
| D | 682/682 | 25/25 | `SharedFeeScaleCheckTest` failed |
| E | 682/682 | 25/25 | `V2WaiverBalanceCheckTest` failed |

All four example checks also passed on `solution/part1.patch`. Expected failures above were assertion failures, not compilation or setup errors.

## Run the example checks

These are real JUnit tests, not patches to apply to the participant material. In an independent checkout of `ex-start` with one alternative applied, copy the desired file(s) from `example-checks` to `src/test/java/com/example/library/fees/service/` and run, for example:

```powershell
$exercise = 'C:\path\to\workshop\exercise'
Copy-Item "$exercise\facilitator\step4\example-checks\ReasonLengthCheckTest.java" 'src\test\java\com\example\library\fees\service\'
mvn -Dtest=ReasonLengthCheckTest test
```

| Defect | Check | Intent |
|---|---|---|
| A | `ReasonLengthCheckTest` | A different 201-character reason must violate the length rule. |
| C | `SaveFailureCheckTest` | A repository failure must propagate, not return a waiver. |
| D | `SharedFeeScaleCheckTest` | The waiver ledger must call the shared exact-scale helper. |
| E | `V2WaiverBalanceCheckTest` | V2 must subtract both payments and waivers. |

Each check is intended to fail on its matching defective patch and pass on B and on `solution/part1.patch`. The D example uses the Spring ASM bytecode reader already supplied by Spring Core: ArchUnit is **not** in `pom.xml` and would require an added test dependency. This is a deliberately narrow structural policy, not a general proof against duplicated logic; it must evolve if the legitimate design changes.

## Debrief

- Which green tests gave you confidence, and what could they not observe?
- What evidence justified saying B was clean rather than merely untested?
- Which findings need a behavior test, and which need a structural rule or hook?
- What are the false-positive and maintenance costs of the helper-reuse check?
- How would you make V2 and storage-failure coverage part of the normal pipeline?
