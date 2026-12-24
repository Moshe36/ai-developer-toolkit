# Step 1 reveal: returned copies go to the wrong reader

## Root cause and trace

The planted change in `FirstUnservedReservationSelector.nextMemberFor` limits the member IDs of existing holds to one before building `served`. This resembles an incorrect assumption that only one copy of a book can be held at a time. When two different readers already have holds, the other reader is not in `served` and can receive another copy instead of the next reader. The repository query has no `ORDER BY`: do not rely on which already-served reader is selected.

For `POST /copies/{copyId}/return`, follow:

1. `LibraryController.giveBack` → `LibraryFacade.giveBack` → `LendingServiceImpl.giveBack` dispatches the return.
2. `ReturnProcessor.process` clears the loan and asks `HoldServiceImpl.placeHold` to assign a hold. The optional `ReturnProcessorV2` calls the same hold service.
3. `HoldServiceImpl` asks `FirstUnservedReservationSelector` for the first eligible reader. The selector queries the held copies and walks reservations in order, but the planted limit makes its set of already-served readers incomplete. The hold service uses the selected ID on the returned copy.

The rule is public: `docs/api.md`, `POST /copies/{copyId}/return`, says the copy is held for the first waiting member without an existing held copy. Reservations remain in the queue until pickup, expiry or cancellation, so the existing holds must all be considered. Restore the complete set and add a regression test for three returns before pickup. When everyone waiting already has a hold, an extra return must become available.

## Why the existing suite missed it

`CopyHoldIntegrationTest` covers no waiting readers, one waiting reader, and two returns with two readers. At the second return only one reader already has a hold, so the truncated set is still complete. The defect appears on a later return with at least two active holds. The reference regression test exercises that gap through the HTTP API.

## Investigation and wrong fixes

Reproduce the desk sequence, inspect the return responses and queue, then trace from the return endpoint into hold assignment and selection. Read the documented rule before changing code. A good fix retains all already-held IDs and preserves queue order and the three-day hold behavior.

Do not delete reservations when a hold is placed: the documented lifecycle keeps them until pickup, expiry or cancellation. Do not remove the first two reservations, hard-code a count or member, sort the held IDs, reject additional returns, or give all returned copies to the queue head. None fixes selection for arbitrary numbers of readers. Do not change the report or suppress the test.

**Expected time:** 15–25 minutes, depending on familiarity with the codebase and test startup time.

## Why this bug

Multiple copies and waiting readers are ordinary library circumstances; the symptom can be reproduced immediately via the public API without changing the clock. The behavior is explicitly documented, and the report describes a librarian's observations without implementation terms. It requires following the return flow into the hold-selection policy, while existing tests miss the third-return case. The one-line truncation is an intentionally wrong but recognizable assumption, not a random crash. The alternative leap-day expiry change is plausible too, but reproducing it through the running API requires controlling the server date or waiting for the relevant year.

## Facilitator verification

Java 21; fresh clones from `history.bundle` at `ex-start`, where the bug is already present in the original selector's history. Apply `part1.patch`, `fix.patch`, then `part2.patch` and `part3.patch` in order with `git apply`. `bug.patch` documents the planted change; do not apply it to `ex-start`. Copy hidden checks into their test packages only while scoring. Their method-level tags separate `new-behaviour` from `regression`.

| State | Regular tests | Step 1 hidden | Part 1 hidden | Part 2 / Part 3 hidden |
|---|---:|---:|---:|---:|
| `ex-start` (bug already present) | 643/643 | new 0/2; regression 3/3 | 0/25 | Not run |
| Part 1 + bug | 682/682 | new 0/2; regression 3/3 | 25/25 | Not run |
| + fix | 683/683 | 5/5 | 25/25 | Not run |
| + parts 2 and 3 | 741/741 | 5/5 | 24/24 | 17/17 and 17/17 |

At the last stage, use `-DexcludedGroups=superseded-by-part2`: one part 1 check is deliberately superseded by ticket 2. Both later patches passed `git apply --check` and applied without conflicts. Both step 1 patches use LF line endings. On the bug, the new-behaviour failures were an already-served reader receiving the third hold and an extra copy being `HELD` instead of `AVAILABLE`. The regression test in `fix.patch` failed on the bug (expected the third reader, got the second) before passing in the fixed regular suite.

The report was reproduced against the running application through HTTP with a fresh in-memory database: Alice and Ben received the first two holds; the third return was also held for Ben, while Clara remained in the queue. The particular duplicate is not guaranteed because the held-ID query is unordered.
