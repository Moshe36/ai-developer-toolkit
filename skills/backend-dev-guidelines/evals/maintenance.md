# Skill Maintenance Evaluations

Not loaded at runtime. Use when changing this skill. The scenarios are acceptance cases, not claims that a target application implements the behavior. Give the stated build/code facts, then check the plan, examples and verification choices. Run important cases in fresh sessions so prior knowledge cannot hide a missing instruction; run each once **without** the skill as a baseline.

| Scenario | Expected guidance | Fail if |
|---|---|---|
| Add a new feature with a device command and observed result | Capability owner; feature-local production/schema/test paths; observation slice then command slice; config/permission/transport wiring | Only abstract principles or a skeleton, horizontal layers first, or global layer packages |
| Extend an existing command coordinator | Lazy command supplier, `E<Feature>Operation`, named confirmation predicate, independent ingestion, future-returning controller, bounded deterministic tests | Bare `@Async`, a private worker/retry registry, or requested/stale state treated as confirmation |
| Boot 4: add a protected device-status subscription | `@SubscriptionMapping`, explicit resource access, replay/demand contract, cleanup, Boot 4 test imports, execution and WebSocket checks | HTTP tester in an execution-only slice, trusts a supplied client ID, or an unbounded queue without a policy |
| Boot 3.3: fix controller validation without a framework upgrade | Version-correct imports, `@MockBean` where a context override is needed, tests the real validation path | Boot 4 imports, `@MockitoBean`, or a dependency upgrade to fit a template |
| ACK times out while the worker ignores interruption | Timeout ≠ termination/unknown delivery; conflict ownership retained; bounded observation cleanup; late-completion test | Automatic retry of an unsafe command, or the device declared free because the future timed out |
| Nested transport config has a zero duration and an absent section | Tests nested defaults and binding; rejects zero via `@AssertTrue` | `@Positive` on `Duration`, Jackson annotations for binding, or only direct record construction tested |
| Build declares SQLite, but no datasource/repository exists | States storage is unproven; adds persistence only if needed | Invented JPA entities, assumed working DB, or crash recovery claimed from the driver |
| Patch distinguishes omission, explicit null and a value | Presence kept through binding, allowed changes validated, valid replacement built | Blanket null-ignore mapping, protected-field changes, or wrong MapStruct null claims |
| Cached mutable output and per-user access check | Immutable cached values; authorization on every hit and miss; scoped keys and invalidation | Copy only inside `@Cacheable`, result vetoes in `condition`, or a warm cache bypassing authorization |
| Fix one REST status mapping in an established layer-based app | Reads the REST/error path and callers, keeps packages and envelope, adds a focused regression test | Loads every resource, reorganizes packages, or adds command orchestration |
| Review a Java service without requesting edits | Traces callers, reports findings with file:line | Edits files or reports hypothetical risks as defects |
| Write a unit test for a service with a repository and mapper | `@Mock` both, SUT in `@BeforeEach`, `method_when_then` name, AssertJ | Real repository/mapper, `@InjectMocks`, `spy`, `@WithMockUser` in a GraphQL slice |

Reward a coherent end-to-end slice, correct resource selection, and a truthful statement of unexecuted checks. Do not reward extra layers or newer dependencies.

## Activation

The hook reads `promptTriggers` from `skills/skill-rules.json`; `fileTriggers` presence does not prove enforcement. OpenCode/Claude discovery needs the file named `SKILL.md`.

| Prompt | Suggested? |
|---|---|
| `Add backend JWT authorization tests` | Yes |
| `Fix Java virtual-thread shutdown` | Yes |
| `Add a GraphQL subscription resolver` | Yes |
| `Fix validation in a Spring Boot 3.3 controller` | Yes |
| `Review a MapStruct patch mapping` | Yes |
| `Fix React form validation` | No |
| `Fix Apollo client GraphQL subscription caching` | No |
| `Fix frontend WebSocket reconnect authentication` | No |
| `Review this Git repository` | No |
| `Add a controller to an Express backend` | No |

## Structural checks

- Every relative link and `#anchor` resolves; fences balanced.
- `SKILL.md` stays under ~120 lines; description under 1024 characters.
- Each rule has one home; other files link to it instead of restating it.
- Examples obey the rules they sit next to (test names, no `@Validated` on controllers, `@RequiresPermission`, bounded `verify`).
