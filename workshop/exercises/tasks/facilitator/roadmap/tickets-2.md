# Task Tracker Roadmap (T13–T24)

## T13 Member email change

Members sometimes change their email address and today there is no way to update it. Let users change a member's email.

- A member's email can be changed with a new, well-formed, non-blank email.
- The new email must be unique, compared case-insensitively, against all other members; a clash is a conflict (409 `EMAIL_TAKEN`).
- Setting a member's email to their own current email (even with different letter case) is accepted.
- Changing the email does not affect the member's tasks.
- An unknown member gives 404.

## T14 Member name change

Names get misspelled or change over time, so users need to correct them.

- A member's name can be changed; the new name must not be blank.
- Tasks assigned to the member show the new name immediately.
- An unknown member gives 404.
- The response returns the updated member.

## T15 Get a single member

Clients can list members but cannot fetch just one, which makes member pages awkward.

- A single member can be fetched by id and returns the same fields as in the member list.
- An unknown member gives 404.
- An id that is not a number gives 400 `INVALID_PARAMETER`.

## T16 Task priority

Teams want to flag which tasks matter most.

- Every task has a priority: `LOW`, `MEDIUM` or `HIGH`. New tasks default to `MEDIUM` when none is given.
- Priority can be given on creation and changed later on its own.
- An unknown priority is rejected with 400.
- A `DONE` task is frozen, so its priority cannot be changed (409).
- Every task response shows its priority; existing tasks count as `MEDIUM`.

## T17 Filter tasks by priority

Once tasks have priorities, people need to find the urgent ones.

- The task list can be narrowed with an optional `priority` filter.
- It can be combined with all existing filters, and all given filters must match.
- An unknown priority value is rejected with 400 `INVALID_PARAMETER`.

## T18 Task list ordering

Lists are currently hard to scan; users want to choose the order.

- The task list accepts an optional sort choice: by due date, by priority, or by creation time.
- Sorting can be ascending or descending; the default stays creation order, oldest first.
- When sorting by due date, tasks without a due date always come last.
- When sorting by priority, ties are broken by creation time.
- An unknown sort choice or direction is rejected with 400 `INVALID_PARAMETER`.

## T19 Task search by text

Finding a task in a long list by scrolling is slow.

- The task list accepts an optional text search that matches tasks whose title or description contains the text, ignoring letter case.
- Blank search text is treated as no search.
- It can be combined with all other filters and sorting.
- A search with no matches gives an empty list.

## T20 Task comments

Teams need to discuss work on a task without changing the title or description.

- A comment has an author (an existing member) and non-blank text of at most 1,000 characters.
- Comments can be added to and listed for a task, oldest first, each with the time it was written.
- An unknown task or author gives 404.
- Comments can still be added to a `DONE` task, since they do not change the task itself.
- Comments cannot be edited or deleted.

## T21 Maximum WIP limit per member

The fixed limit of 5 in-progress tasks does not suit every team, and some members work part time.

- Each member has a limit of in-progress tasks, defaulting to 5 for everyone, including existing members.
- The limit can be changed to any whole number from 1 to 20; other values are rejected with 400.
- All existing in-progress rules use the member's own limit instead of 5.
- Lowering the limit below the number of tasks a member already has in progress is accepted and does not move any task; it only blocks further tasks from entering in progress.
- Member responses show their limit.

## T22 Reopen a done task

Tasks are sometimes marked done by mistake, and today a done task is frozen forever.

- A `DONE` task can be reopened, which moves it back to `TODO`.
- Reopening clears the completion time and keeps the assignee, title, description and due date.
- Reopening a task that is not `DONE` is a conflict (409).
- After reopening, all normal rules apply again, including the in-progress limit when it is later moved.
- Reopening an unknown task gives 404.

## T23 Completed tasks report

Managers want to know how much work got finished and when.

- A read-only report shows how many tasks were completed per day over a requested date range (UTC days, based on completion time), including days with zero.
- The range has a start and an end date, both required; the end must not be before the start and the range may not exceed 90 days (400 otherwise).
- An optional member filter limits it to that member's tasks; an unknown member gives 404.
- Tasks that were done before completion times were recorded are not counted.

## T24 Overdue report by member

Operators want to see who is carrying late work.

- A read-only report lists every member with the number of their overdue tasks, using the same definition of overdue as the task list.
- Members with no overdue tasks appear with zero.
- Members are ordered by overdue count, highest first, then by name ignoring case, then by id.
- Unassigned overdue tasks are shown as a separate total in the report.
