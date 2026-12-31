---
name: backend-pr-review
description: Use when reviewing someone else's Java/Spring backend pull request on Azure DevOps (a PR id or azuredevops URL) - checks it against its linked story/task scope, the team backend conventions and, when the repo has docs/how-bnet-works, the BNET business rules, then posts short human-sounding comments on the PR.
---

# Backend PR Review

Review another person's backend PR against what it was asked to do, then post comments to Azure DevOps. Scope comes from the linked work items; conventions from the `backend-dev-guidelines` skill; business rules from `<repo>/docs/how-bnet-works/` when it exists. Repo-local `.agents/skills/*` win on conflict.

Subagents do the reading and return proof-carrying results. The main agent orchestrates, checks the proof and writes.

## 1. Fetch (main agent)

From the repo root, follow [resources/ado-api.md](resources/ado-api.md):
- PR metadata, latest iteration's changed files, existing threads, linked work item ids.
- `git fetch origin`. The real diff is `git diff <targetCommit>...<sourceCommit>`. Files are read at `<sourceCommit>` (`git show <sha>:<path>`), never the working tree.

Skip non-backend files (frontend, generated, lockfiles).

## 2. Briefs (subagents, in parallel)

Give each the repo path, both commits and the file list. Tell them: read-only, post nothing. In OpenCode pass `model`.

**Scope brief** (cheap model: haiku / mini / flash class). Give it the work item ids and `resources/ado-api.md`. Returns:

```
TASK: id, title, goal
AC: every line, numbered, word for word
EDGE CASES: word for word
OUT OF SCOPE / OPEN ITEMS: word for word
PARENT STORY: only the lines that bear on this task
DEPENDENCIES: id, title, state, whether merged
NAMED SPECS: name -> path if found in the repo, else MISSING
```

**Domain brief** (mid-tier model: sonnet class). Only if `docs/how-bnet-works/START_HERE.md` exists. It reads START_HERE, uses § Reference Map to pick the files matching the diff and the task title, reads the matching sections plus `core/glossary.md` for terms. Never transcripts. Layers matter: core vs demo vs real EMS; the demo ICD is not the real API. Returns:

```
RULE: statement | quote | file:section
NOT COVERED: things the diff does that the docs say nothing about
```

No linked work item → ask the user for the scope, or continue and say the review has none. A spec is MISSING → ask the user for it; never guess its content.

## 3. Review (subagents, in parallel, after the briefs)

Give each the commits and this contract:

```
Review only the changed lines and what they directly break.
Findings, one per line, no prose:
file | line | AC, rule or doc ref (quoted) | evidence (quote code) | blocker/major/nit
Return NONE if nothing is wrong. Do not report style the repo itself does not follow.
```

- **Scope + logic reviewer** (mid-tier): both briefs pasted in full. First returns one row per AC and edge case: `id | met / not met / unclear | code quote`. Then findings: domain and behaviour bugs.
- **Conventions reviewer** (cheap): `backend-dev-guidelines` SKILL.md plus only the resources the changed files touch (tests → testing.md, GraphQL → graphql.md, ...). House rules always apply. For every changed controller and service, list its injected fields and cross-feature imports and check each against the **Layers** rule.
- **Test reviewer** (mid-tier), whenever the PR changes or should have changed tests: the whole testing skill, `<repo>/.agents/skills/*testing*/SKILL.md` if present, else `backend-dev-guidelines/resources/testing.md`. Returns one row per changed test file, then findings: `file | clean / breaks rule (quoted)`. Also flag AC and edge cases with no test. Existing tests breaking the same rule do not cancel a finding on new test code.

## 4. Verify (main agent)

For every finding and every `not met` / `unclear` row, check the quoted code at the source commit and the quoted AC or rule. Then sort:

| Kind | Goes to |
|---|---|
| AC or edge case not met | PR comment, usually blocker |
| Bug or convention breach in scope | PR comment |
| Code follows the AC but the docs disagree | note to the user, not a PR blocker |
| Out of the task's scope | note to the user |

Drop only: already raised in an existing thread, duplicates, pure taste with no rule, or disproven. Disproven means you opened the code or doc that disproves it and can name it; "looks unproven" or one wrong detail in an otherwise right finding is not enough.

Keep at most ~10 comments. Fewer good comments beat many weak ones.

## 5. Write comments

One thread per finding, anchored at file:line. Write like a teammate on chat:

- 1-2 sentences: what's wrong, why it matters, the fix or a question.
- Plain text. No headers, bold, bullets, emoji, praise, "Consider...", or restating the code.
- `nit:` prefix for minor points. Blockers say so plainly ("This will break X").
- Never cite review labels (`AC1`, `E2`, finding numbers): they mean nothing to the author. Say the requirement in plain words: `The task asks for X, but ...`.
- Cite a doc only when the author may not know the rule: `(see how-bnet-works core/presets.md)`.

Good: `This catches the exception and returns null, so the caller NPEs later. Can we throw a DomainException with a code instead?`
Good: `nit: E prefix for enums - PresetKind -> EPresetKind.`
Good: `Frequencies are checked against the waveform range here, but the antenna band is what limits them (core/networks.md). A valid preset can get rejected.`
Bad: `**Issue: Exception Handling** 🚨 The current implementation catches a generic exception and returns null, which may lead to potential NullPointerExceptions downstream. Consider refactoring to...`

Add one general (non-file) comment only when there are blockers, one line: `Two blockers inline (null return in X, wrong band check in Y), rest are small.`

## 6. Preview, then post

Show the user:
- the AC table (`AC | status`),
- REQUIRED: the test table (`test file | testing skill used | verdict`), even when everything is clean,
- the comment table (`# | file:line | severity | comment`),
- notes (out of scope, doc-vs-AC conflicts) and dropped findings with the reason, one line each.

Post only after the user says `post` or `post 1,3,5`. Then post via [resources/ado-api.md](resources/ado-api.md) and report the thread ids. Never vote or approve.

## Common mistakes

- Judging code before knowing the task: asked-for behaviour gets flagged, missing behaviour gets missed.
- Loading all of `how-bnet-works` or all guideline resources. Pick sections.
- Posting the subagents' raw output. Verify first.
- Long, polite, structured comments. One or two plain sentences.
- Reviewing the local working tree instead of the PR's source commit.
