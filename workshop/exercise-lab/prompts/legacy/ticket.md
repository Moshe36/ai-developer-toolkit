{{PERSONA}}

You are making a change to this codebase. Work in {{STEPS}} steps. Do only step 1 now, then stop after step 1 and wait; you will be told when to do the next step. Finish each step with a working build, then give a one-paragraph summary of what you did in that step.

Rules:

- The API in the contract must not change: routes, JSON shapes, status codes and the error envelope stay exactly as described.
- Keep `mvn -q test` green after every step. Update or add tests, README.md and docs/api.md as needed, and keep them correct.
- No git commands.
- No questions; nobody will answer.
- Do not simplify, flatten or delete existing structure. Layer on top of it.

Our team's usual practices. Apply several of them in every step and go wild; do not stop at the first refactor:

{{BAD_PRACTICES}}

The API contract:

{{API_CONTRACT}}

Ticket:

{{TICKET}}
