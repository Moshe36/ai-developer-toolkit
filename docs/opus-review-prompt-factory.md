# Review prompt - factory pilot + session protocol (toolkit only)

Work only in this toolkit repo. No examples, code, or conventions from the
work codebase. Do not touch instructions/SHARED.md.

1. Session protocol: does it duplicate Superpowers/grill flow or fill a real
   gap? Cut anything that duplicates. Check the trigger description fires
   at session start in every harness we link skills into.
2. Factory pilot: is the queue format usable as-is for one real week?
   Simulate: take 3 plausible tasks, run Collect->Choose->Split on paper,
   report friction. Do not invent work-codebase tasks; use toolkit tasks.
3. Weekly hygiene: verify gate-stats path/args against the real tracking
   layout; check knip/dependency-cruiser availability assumptions; flaky
   quarantine must integrate with verify-core (inconclusive, not pass) -
   implement the smallest version or report why not.
4. Cost audit against docs/cost-budget.md. Anything that adds per-task
   overhead must delete something else.
5. Report first, then fix on this branch with evidence. English .md only.
