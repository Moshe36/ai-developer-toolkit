# Task Tracker

A small backend for tracking tasks and the people who work on them. Clients talk to it with JSON over HTTP.

- **Members** have a name and an email address. You can create, list and fetch them, and change a member's name or email.
- **Comments** let members discuss a task without changing it; they can be added and listed.
- **Tasks** have a title, an optional description, a status (`TODO`, `IN_PROGRESS` or `DONE`) and an optional assignee (a member). You can create, list and fetch tasks, change a task's title and status and assign or unassign a task, and set or remove a due date.

Data is kept in an in-memory H2 database, so it is lost when the application stops.

## Business rules

- A new task always starts as `TODO` and has no assignee.
- Member name, member email and task title must not be blank; the email must be well formed.
- The title of a task can be changed (`PUT /tasks/{id}/title`); the new title must not be blank, and status and assignee are unaffected.
- A task may have an optional due date (an ISO-8601 instant), set on creation or via `PUT /tasks/{id}/due-date`, and removed with `DELETE /tasks/{id}/due-date` (or by sending `null`). A due date in the past, judged by the application's `Clock`, is rejected with 400. The due date of a `DONE` task cannot be changed or removed (409).
- A task may have an optional description (max 2,000 characters, longer is 400), set on creation or via `PUT /tasks/{id}/description`. An empty description is treated as none.
- Member emails are unique (compared case-insensitively). Creating a second member with the same email is a conflict (409).
- A single member can be fetched with `GET /members/{id}`; an unknown member gives 404 and a non-numeric id gives 400 `INVALID_PARAMETER`.
- A member's name can be changed (`PUT /members/{id}/name`); the new name must not be blank. Tasks assigned to the member show the new name immediately; an unknown member gives 404. The updated member is returned.
- A member's email can be changed (`PUT /members/{id}/email`); the new email must be non-blank and well formed, and unique case-insensitively among the other members (409 `EMAIL_TAKEN`). Setting a member's own current email (even in different letter case) is accepted. Tasks are unaffected; an unknown member gives 404.
- A task cannot be moved to `IN_PROGRESS` or `DONE` until it has an assignee (409).
- A task that is `DONE` is frozen: its title, description, due date, status and assignee can no longer be changed (409), unless it is reopened (see below).
- Every member has a WIP limit (`wipLimit`, default 5 for everyone, including existing members), the maximum number of tasks they can have IN_PROGRESS at once. It can be changed with `PUT /members/{id}/wip-limit` to any whole number from 1 to 20 (anything else is 400); lowering it below the member's current in-progress count is accepted and moves no task, it only blocks further tasks from entering in progress. Member responses show `wipLimit`. Moving a task to IN_PROGRESS beyond the assignee's limit, or reassigning an in-progress task to a member already at their limit, is refused with 409 WIP_LIMIT_REACHED. Moving tasks to DONE or back to TODO frees capacity; other statuses do not count.
- An assigned task can be unassigned (`DELETE /tasks/{id}/assignee`). Unassigning a task with no assignee changes nothing. A task that is `IN_PROGRESS` cannot be unassigned (409), since in-progress work must have an owner.
- Listing tasks can be narrowed with an optional `status` query parameter (`GET /tasks?status=DONE`); an unknown status is rejected with 400.
- Listing tasks can also be narrowed with an optional `assigneeId` query parameter (`GET /tasks?assigneeId=1`); it can be combined with `status` and both must match. A member with no tasks gives an empty list; an unknown member gives 404.
- Listing tasks can be limited to tasks with no assignee with `unassigned=true` (`GET /tasks?unassigned=true`); it can be combined with `status` but not with `assigneeId` (400).
- A task is overdue when it has a due date earlier than today (the start of the current UTC day, per the application's `Clock`) and is not `DONE`. Tasks without a due date are never overdue. Every task response has a boolean `overdue`, and `overdue=true` on `GET /tasks` returns only overdue tasks; it can be combined with `status`, `assigneeId` and `unassigned`.
- `GET /reports/task-counts` is a read-only report with the number of tasks per status (all statuses, zero included), the number of unassigned tasks and the number of overdue tasks, computed from current data. The optional `assigneeId` query parameter limits it to one member's tasks (unknown member gives 404; `unassigned` is then 0).
- `GET /reports/member-workload` is a read-only report listing every member (zeros if they have no tasks) with `open` (`TODO` + `IN_PROGRESS`) and `done` task counts, ordered by open count descending, then by name.
- `GET /reports/overdue-by-member` is a read-only report listing every member (zero if none) with the number of their overdue tasks, using the same definition of overdue as the task list, ordered by overdue count descending, then by name (ignoring case), then by id. Overdue tasks without an assignee are shown as a separate total (`unassignedOverdue`).
- `GET /reports/completed-tasks` is a read-only report of how many tasks were completed per day (UTC days, from completedAt) for the required `start` and `end` dates (`YYYY-MM-DD`, both inclusive), with every day in the range listed, zero included. `end` must not be before `start` and the range may not exceed 90 days (400 `INVALID_PARAMETER` otherwise; a missing or malformed date is also 400). The optional `assigneeId` query parameter limits it to one member's tasks (unknown member gives 404). Tasks that were done before completion times were recorded (no `completedAt`) and reopened tasks are not counted.
- Every task has a priority: LOW, MEDIUM or HIGH, defaulting to MEDIUM (also for tasks that existed before this feature). It can be given on creation and changed with PUT /tasks/{id}/priority. An unknown priority is rejected with 400; the priority of a DONE task cannot be changed (409). Every task response shows priority.
- Listing tasks can be ordered with `sort` (`dueDate`, `priority`, `createdAt`) and `direction` (`asc`, `desc`), e.g. `GET /tasks?sort=dueDate&direction=desc`. The default is creation order, oldest first. Tasks without a due date always come last when sorting by due date; priority ties are broken by creation time. An unknown `sort` or `direction` is rejected with 400 `INVALID_PARAMETER`.
- Listing tasks can be narrowed by priority with `priority` (`GET /tasks?priority=HIGH`); it can be combined with all other filters and all given filters must match. An unknown priority is rejected with 400 `INVALID_PARAMETER`.
- Listing tasks can be searched by text with `search` (`GET /tasks?search=docs`): only tasks whose title or description contains the text, ignoring letter case, are returned. Blank text is treated as no search; it can be combined with all other filters and sorting; no matches gives an empty list.
- A task can have comments: POST /tasks/{id}/comments adds one with an existing member as uthorId and non-blank 	ext of at most 1,000 characters, and GET /tasks/{id}/comments lists them oldest first, each with its creation time (from the application's Clock). An unknown task or author gives 404. Comments can be added to a DONE task (they do not change the task) and cannot be edited or deleted.
- A `DONE` task can be reopened with `POST /tasks/{id}/reopen`: it moves back to `TODO`, `completedAt` is cleared, and assignee, title, description and due date are kept. Reopening a task that is not `DONE` is a conflict (409 `TASK_NOT_DONE`); an unknown task gives 404. Normal rules (including the WIP limit) apply again afterwards.
- Referring to a task or member that does not exist gives 404.
- Every error uses the same JSON envelope, described in [docs/api.md](docs/api.md).
- When a task moves to `DONE`, its completion time (`completedAt`) is recorded from the application's `Clock`. Task responses include it, or `null` if the task is not done (or was done before this feature existed). Since `DONE` tasks are frozen it never changes.
- Creation time of a task comes from an injectable `java.time.Clock` bean.

## Build, test, run

Requires Java 21 and Maven.

```
mvn package        # build (runs the tests)
mvn -q test        # run the tests only
mvn spring-boot:run
```

The application listens on http://localhost:8080. See [docs/api.md](docs/api.md) for the endpoints.
