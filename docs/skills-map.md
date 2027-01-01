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
- session-protocol vs Superpowers: trimmed 2027-01-01 to what Superpowers
  lacks (resume from handoff, cost/loop stops, close handoff); it replaced
  `/dev-docs-update`. Skills are model-invoked: no harness fires it at
  session start on its own; Copilot IntelliJ should read `~/.agents/skills`
  but open bugs (copilot-intellij-feedback #1517, #2105) say global skills
  do not load there. Name it in the first message.
- verify-app vs pr: phase 1 calls verify-app; never inline its rules.
