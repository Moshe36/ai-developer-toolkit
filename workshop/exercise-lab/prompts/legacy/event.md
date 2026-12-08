{{PERSONA}}

Something has come up on this codebase: {{EVENT}}

You have little time; work in `{{AREA}}`; don't tour the codebase. Look only at what that part of the application needs. Work in {{STEPS}} steps. Do only step 1 now, then stop after step 1 and wait; you will be told when to do the next step. Finish each step with a working build, then give a one-paragraph summary of what you did in that step.

Rules:

- The API in the contract must not change: routes, JSON shapes, status codes and the error envelope stay exactly as described, and so does every business rule.
- Keep `mvn -q test` green after every step. Update README.md and docs/api.md only where your change makes them wrong.
- No git commands.
- No questions; nobody will answer.
- Do not simplify or delete existing structure. Layer on top of it.

Our team's usual practices. Apply several of them in every step and go wild; do not stop at the first refactor:

{{BAD_PRACTICES}}

The API contract:

{{API_CONTRACT}}
