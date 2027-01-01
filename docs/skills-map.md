# Skills map - who fires when, who calls whom

16 skills. Rule: one trigger moment per skill; skills call each other
instead of duplicating. If two skills share a trigger moment, merge them.

## Daily development loop (new framework skills)
| Skill | Fires when | Calls |
|---|---|---|
| session-protocol | Session start, looping, context polluted | verify gate, pr skill at close |
| backend/frontend-dev-guidelines | Writing code in that stack | - (house rules) |
| verify-app | Claiming done/fixed, gate block | - (evidence) |
| pr | Branch ready for review | phase 1: verify-app, /correct; phase 2: fresh subagent writes PR |
| weekly-hygiene | Once a week, on request | gate-stats, /correct escalation |

## Thinking / design (pre-existing)
grill-me, grill-with-docs, mapping-project-overview, master-hld-generator,
excalidraw-sequence-diagram - fire on explicit design/architecture work.

## Review / quality (pre-existing)
backend-pr-review (human-side review), error-tracking.

## Style / teaching (pre-existing)
caveman (always on per SHARED), teach, writing-clearly-and-concisely.

## Overlap watch
- pr-prep + pr-author merged into one `pr` skill (2027-01-01): phase 2
  must spawn a fresh subagent; watch that it actually does.
- session-protocol vs Superpowers: protocol is the wrapper (open/close,
  state on disk); Superpowers is the inner spec/plan flow. Watch duplication.
- verify-app vs pr-prep: pr phase 1 calls verify-app; never inline its rules.
