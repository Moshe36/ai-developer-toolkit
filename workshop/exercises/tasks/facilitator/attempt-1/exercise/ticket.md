# Task labels

Teams want to group and find tasks by topic (for example "backend", "urgent-customer", "docs"). Let tasks carry labels that can be added, removed, shown on every task, and used to narrow the task list.

## Business rules

- A task can have any number of labels, up to 10 per task. A new task has none.
- A label is a short piece of text, 1 to 30 characters after removing leading and trailing spaces. A blank label is not allowed. Labels may contain letters, digits, spaces, dashes and underscores only.
- Labels are compared ignoring letter case: "Docs" and "docs" are the same label. A task cannot carry the same label twice; adding a label the task already has changes nothing. The label keeps the spelling it was first added with on that task.
- Labels can be given when a task is created, and added to or removed from an existing task one at a time. Removing a label the task does not have changes nothing.
- Adding or removing a label on a task that is `DONE` is not allowed, like every other change to a finished task. Reopening a task keeps its labels.
- Every task response shows its labels, as a list ordered alphabetically ignoring letter case (empty if none). Tasks that existed before this feature have no labels.
- The task list can be narrowed to tasks that carry a given label (ignoring letter case). It can be combined with all other filters and with sorting, and all given filters must match. A label nobody uses simply gives an empty list.
- The task list text search also matches labels: a task is found if its title, description or any of its labels contains the text, ignoring letter case.
- A new brand-new read-only operation `GET /labels` lists every label currently in use on at least one task, each with the number of tasks that carry it, ordered by count (highest first), then alphabetically ignoring letter case. Labels are shown in lower case there. It counts tasks in all statuses.
- Invalid label input is rejected with a clear message pointing to the offending field, and nothing is changed on the task in that case.
