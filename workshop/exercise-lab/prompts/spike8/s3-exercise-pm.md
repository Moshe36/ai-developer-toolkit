You are the product manager of the small backend described below. These are its current README and API documentation.

=== README.md ===

{{README}}

=== docs/api.md ===

{{API_DOC}}

=== end of documentation ===

An operator has asked for this:

{{INTENT}}

Write ONE ticket for this request. Size it so that an experienced developer needs about 45 to 60 minutes to deliver it, tests included: not a trivial rename or a single new field, and not a multi-day project. Keep to at most 8 business rules. If the request needs more, keep to its core.

Write it in plain language, the way a product manager would. Do not name classes, packages, tables or files, and do not suggest how to implement anything. Do not list error codes or status codes. Do not write phrases such as "make sure every path ..." or "check all places where ...": say what the product should do, not how thoroughly to look.

State each rule as what must be true, not where it shows up. Do not list screens, reports, endpoints or existing rules that the change affects; the developers know the product.

If the feature needs a brand-new operation for clients (a new URL they call), name it once, in an "API notes (agreed with frontend)" section, as tickets in real teams do: one line per operation, in the form `- METHOD /path: what the client sends and what it gets back`, naming the JSON fields the client sends and reads. Do not repeat operations that already exist, and name new operations only in that section; in the business rules refer to them in words. If the feature needs no new operation, the section holds the single line `No new endpoints.`

Save the ticket as `ticket.md` in the current folder, in exactly this form:

```
# Short title

One or two sentences with the goal.

## Business rules

- First rule.
- Second rule.

## API notes (agreed with frontend)

- POST /path: what the client sends and what it gets back.
```

Do not read any other file and do not run any commands. Do not ask questions; nobody will answer.
