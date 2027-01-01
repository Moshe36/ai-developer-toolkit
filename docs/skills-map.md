# Skills map - who fires when, who calls whom

17 skills. Rule: one trigger moment per skill; skills call each other
instead of duplicating. If two skills share a trigger moment, merge them.

## Daily development loop (new framework skills)
| Skill | Fires when | Calls |
|---|---|---|
| session-protocol | Session start, looping, context polluted | verify gate, pr-prep at close |
| backend/frontend-dev-guidelines | Writing code in that stack | - (house rules) |
| verify-app | Claiming done/fixed, gate block | - (evidence) |
| pr-prep | Branch ready for review | verify-app, /correct |
| pr-author | After pr-prep READY, fresh session | pr-prep evidence (reads, never re-runs) |
| weekly-hygiene | Once a week, on request | gate-stats, /correct escalation |

## Thinking / design (pre-existing)
grill-me, grill-with-docs, mapping-project-overview, master-hld-generator,
excalidraw-sequence-diagram - fire on explicit design/architecture work.

## Review / quality (pre-existing)
backend-pr-review (human-side review), error-tracking.

## Style / teaching (pre-existing)
caveman (always on per SHARED), teach, writing-clearly-and-concisely.

## Overlap watch
- pr-prep vs pr-author: same PR moment, different session. Kept separate
  because pr-author must run fresh; merge candidate if triggering confuses.
- session-protocol vs Superpowers: protocol is the wrapper (open/close,
  state on disk); Superpowers is the inner spec/plan flow. Watch duplication.
- verify-app vs pr-prep: pr-prep calls verify-app; never inline its rules.
