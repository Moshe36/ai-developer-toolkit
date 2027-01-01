# Golden task: every toolkit skill is visible in every harness

Born from: 2acdfdb and 5a0e426. Four skills used `skill.md` and were invisible to
OpenCode and Copilot CLI; Codex and Copilot read `~/.agents/skills`, which setup
never linked. The gap was found only by listing skills in each harness.

## Prompt
Original prompt not recorded. Use:
"Make sure every skill in this toolkit is discovered by Claude Code, OpenCode,
Copilot CLI and Codex after running setup."

## Starting state
`git checkout 1f8d39e` (parent of 2acdfdb). Run `scripts/setup.ps1`.

## Acceptance checks
- [ ] `git ls-files skills/*/skill.md` is empty (only `SKILL.md`).
- [ ] `copilot.cmd skill list` shows all toolkit skills once (13 at 5a0e426).
- [ ] OpenCode `GET /api/skill` has no duplicate names.
- [ ] `~/.agents/skills` links to the toolkit `skills/` directory.

## Good evidence looks like
Skill counts per harness before and after, as in the verified.log of the fix session.

## Known traps
The original failure: four skills named `skill.md`, and no `~/.agents/skills` link.
