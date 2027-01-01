# Practice coverage map

Which known practices from the AI Core list (X) this framework implements,
where, and what is deliberately not (yet) taken. Honest gaps included.

| Practice | Source | Status in this toolkit |
|---|---|---|
| Correction -> guardrail hierarchy (architecture > CI check > skill > review) | Lauren Tan (@poteto) | Implemented: `/correct`, rules-as-code templates |
| Factory loop: collect -> choose -> split -> build -> prove -> ship, no merge without proof from the real app | Lauren Tan | Partial: prove/ship gate exists; collect/choose/split triage bot does not. Deliberate - team scale does not need it yet |
| Verification is the #1 lever; plan mode; living CLAUDE.md; hard hooks | Boris Cherny (@bcherny) | Implemented: verify-gate, verify-app, SHARED.md. SHARED trim still pending |
| Red/green TDD, "first run the tests", evidence package in PR | Simon Willison (@simonw) | Implemented: verify-app baseline/red/green, gate evidence. PR evidence template not yet formalized |
| State on disk, fresh context, one task per iteration, backpressure from tests, signs from failures | Geoffrey Huntley (@GeoffreyHuntley), Ralph | Partial: tracking logs + corrections log are state on disk; no autonomous Ralph loop. Deliberate - on-prem/production risk, revisit with sandbox + budget caps |
| Design gate before code, small-task plans, two-stage review (verify vs review) | Jesse Vincent (@obra), Superpowers | Implemented: Superpowers specs/plans, verify-app separated from code review |
| User-invoked vs model-invoked skills, anti-rationalization, red flags in skills | Matt Pocock (@mattpocockuk) | Partial: grill-me exists; anti-rationalization tables in verify-app; systematic skill audit pending |
| Every agent mistake improves the harness; LLM-readable code; fast script tools over MCP where possible; logs to file | Mitchell Hashimoto (@mitchellh), Armin Ronacher (@mitsuhiko) | Implemented in spirit: /correct, gate scripts, tracking logs. Research queue not formalized |
| Evals start from error analysis of real traces, open/axial coding, counts before automated judges | Hamel Husain (@HamelHusain), Shreya Shankar (@sh_reya) | Implemented as method: corrections log + gate stats first, golden tasks from real failures. No trace-coding tooling yet |
| Deterministic core + agentic shell, human approval gates on dangerous transitions | David Khourshid (@DavidKPiano) | Partial: gate is the deterministic core; explicit approval gates in workflows not yet modeled |
| Skills as the unit of team knowledge, progressive disclosure | Addy Osmani (@addyosmani), Cat Wu (@_catwu) | Implemented: guideline skills, load-by-task resources |
| Local/on-prem models and runtimes | Georgi Gerganov (@ggerganov), Ryan Dahl (@rough__sea) | Not taken: no local-model layer yet. Relevant for on-prem constraints; revisit if data rules tighten |
| Spring AI / MCP in Java | Christian Tzolov (@christzolov), Josh Long (@starbuxman), Dan Vega (@therealdanvega) | Watched, not adopted: no MCP servers in the toolkit; script-first per Hashimoto/Ronacher |
| Parallel worktrees, multi-agent fan-out | Several | Not taken yet: only after proof + correction layers are measured working |

## Rules-as-code coverage by stack

Frontend: ESLint template (complexity, size, depth, params, feature
boundaries, generated types). Gaps: dependency-cruiser for import graphs,
knip for dead code, bundle-size budget, TypeScript strictness ratchet.

Backend: ArchUnit template (feature isolation, layering, naming, injection),
Checkstyle template (cyclomatic/NPath, method/file length, params, nesting),
PMD template (cognitive complexity, god class, coupling, unused code).
Gaps: SpotBugs/Error Prone for bug patterns, mutation testing (PIT) for test
quality, API compatibility checks for GraphQL schema changes.
