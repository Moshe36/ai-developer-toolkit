# The workflow - what should happen, and how you know it didn't

```mermaid
flowchart TD
    A[Task queue: collect] --> B{Human chooses 1-3}
    B --> C[Session opens: session-protocol<br/>goal, state on disk, baseline]
    C --> D[Superpowers: grill / spec / plan]
    D --> E[Build slice<br/>guidelines skill for the stack]
    E --> F{Verify gate<br/>script, automatic}
    F -->|block| E
    F -->|pass| G[pr skill phase 1: prove<br/>rules, tests, verify-app]
    G -->|NOT READY| E
    G -->|READY| H[pr skill phase 2: fresh subagent<br/>business visual + reviewer guide]
    H --> I{Human reviews, approves, merges}
    I --> J[Corrections -> /correct<br/>weekly-hygiene + scorecard]
    J --> A
```

## Stage by stage: expected, and the tell that it was skipped
| Stage | What should happen | Tell it was skipped |
|---|---|---|
| Choose | Capacity stated, 1-3 tasks marked | Work starts on unchosen tasks |
| Session open | Goal + slice stated, baseline run | Agent codes before stating goal |
| Superpowers | Grill/spec/plan file exists before code | Code first, plan written after (or never) |
| Build | Guideline skill loaded for the stack | House-rule violations in review |
| Verify gate | Fast check runs at stop, evidence written | No verified.log; "done" with no counts |
| pr phase 1 | Verdict READY with evidence package | PR opened with no verdict/counts |
| pr phase 2 | Fresh subagent, one business visual | PR body restates commit messages |
| Human merge | Reviewer guide used, questions answered | Rubber-stamp merge, no questions ever |
| Learn | Corrections logged, weekly numbers | Same correction given twice |

## Can we be sure Superpowers (or any skill) triggers?
No. Skills are model-invoked: the description makes triggering likely,
never certain. Only three things in this system are guaranteed:
1. **Hooks/scripts** - the verify gate and pre-push run regardless of model.
2. **Explicit invocation** - you or a command naming the skill.
3. **CI** - independent of the agent entirely.
Everything else is probability. That is why the design puts hard checks in
scripts and treats skills as guidance: a skipped skill degrades quality,
a skipped gate would break trust - so the gate is not a skill.

Mitigations, cheapest first:
- Sharp trigger descriptions with boundaries (done; audit in skills-map).
- Session-protocol open step names the expected skills for the slice, so a
  skip is visible in the transcript, not silent.
- Golden task: "skills visible in all harnesses" already exists in evals/;
  add one that a fresh session on a feature task produces a plan file
  before code. Run it when skills/models change.
- If triggering proves unreliable in week 1 data, escalate: explicit
  commands (/plan, /pr) instead of hoping, or a UserPromptSubmit hook that
  injects the checklist. Decide from numbers, not vibes.
