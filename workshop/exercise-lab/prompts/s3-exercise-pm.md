You are the product manager of the small backend described below. These are its current README and API documentation.

=== README.md ===

{{README}}

=== docs/api.md ===

{{API_DOC}}

=== end of documentation ===

Write ONE ticket for the next feature of this product: something a real user or operator would plausibly ask for next, building on what the product already does today. Size it so that an experienced developer needs about 45 to 60 minutes to deliver it, tests included. It is not a trivial rename or a single new field, and not a multi-day project.

Write the goal in one or two plain-language sentences, and the business rules as a short bullet list in plain language, the way a product manager would. Do not name classes, packages, tables or files, and do not suggest how to implement anything. Do not list error codes or status codes. Do not write phrases such as "make sure every path ..." or "check all places where ...": say what the product should do, not how thoroughly to look. Do not name endpoints, unless clients need a brand-new operation; then name it once, the way the API documentation above names its operations.

Save the ticket as `ticket.md` in the current folder. Its first line is a heading of exactly this form, followed by the goal and the rules:

```
# Short title
```

Do not read any other file and do not run any commands. Do not ask questions; nobody will answer.
