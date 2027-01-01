# Review prompt (strong model at work)

Review branch `correction-measurement` against main. Toolkit repo only - no
examples, code, or conventions from any work codebase. Ordering and
improvements; do not invent new house rules.

Check, with evidence:
1. `/correct` command: does the level hierarchy (architecture > automated
   check > skill text > human review) match how corrections actually happen
   here? Is anything missing or overbuilt?
2. ESLint template: are the complexity/size thresholds sane for our frontend,
   and do the no-restricted-imports patterns match the real feature layout
   and generated-types path in the guideline skill? Fix mismatches.
3. ArchUnit template: package/layer/naming assumptions vs the backend
   guideline skill. Fix mismatches; flag rules that would flood legacy code
   and need a baseline/ratchet instead.
4. Measurement: is gate-stats reading the log files the gate actually writes
   today (names, locations, formats)? Run it against a real tracking
   directory and show the output. Are the weekly metrics collectible without
   manual work?
5. Golden tasks: propose the first 3 tasks from real recent failures, using
   the template. No invented tasks.
6. Cost: what does this layer add per task in tokens/time? Where can it be cut?

Output: findings by file, fixes as commits on this branch, and a short verdict
on what to merge, tune, or drop. English only in all .md files.
