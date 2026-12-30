# API

All requests and responses are JSON (`Content-Type: application/json`). Task statuses: `TODO`, `IN_PROGRESS`, `DONE`.

## Members

### POST /members

Create a member.

Request:
```json
{ "name": "Ada Lovelace", "email": "ada@example.com" }
```

Response `201 Created`:
```json
{ "id": 1, "name": "Ada Lovelace", "email": "ada@example.com", "wipLimit": 5 }
```

Errors: `400` (blank name, missing or malformed email), `409` `EMAIL_TAKEN` (field `email`).

### GET /members

Response `200 OK`:
```json
[ { "id": 1, "name": "Ada Lovelace", "email": "ada@example.com", "wipLimit": 5 } ]
```

### GET /members/{id}

Fetch a single member.

Response `200 OK`: the member, with the same fields as in the list.
```json
{ "id": 1, "name": "Ada Lovelace", "email": "ada@example.com", "wipLimit": 5 }
```

Errors:
- `400` `INVALID_PARAMETER` (`field` is `id`) if `id` is not a number.
- `404` `NOT_FOUND` member does not exist.

### PUT /members/{id}/name

Change a member's name. Tasks assigned to the member show the new name immediately.

Request:
```json
{ "name": "Ada King" }
```

Response `200 OK`: the updated member.
```json
{ "id": 1, "name": "Ada King", "email": "ada@example.com", "wipLimit": 5 }
```

Errors:
- `400` `VALIDATION_FAILED` (`field` is `name`) missing or blank name.
- `404` `NOT_FOUND` member does not exist.
### PUT /members/{id}/email

Change a member's email. The new email must be unique (case-insensitive) among all other members; the member's own current email is accepted (including a change of letter case). The member's tasks are not affected.

Request:
```json
{ "email": "ada@new.example.com" }
```

Response `200 OK`: the updated member.
```json
{ "id": 1, "name": "Ada Lovelace", "email": "ada@new.example.com", "wipLimit": 5 }
```

Errors:
- `400` `VALIDATION_FAILED` (`field` is `email`) missing, blank or malformed email.
- `404` `NOT_FOUND` member does not exist.
- `409` `EMAIL_TAKEN` (`field` is `email`) another member already has that email.

### PUT /members/{id}/wip-limit

Change a member's limit of tasks that may be `IN_PROGRESS` at once. Every member has `wipLimit` in responses; it defaults to 5 (also for members that existed before this feature). It must be a whole number from 1 to 20. Lowering it below the number of tasks the member already has in progress is accepted and moves no task; it only blocks further tasks from entering `IN_PROGRESS`.

Request:
```json
{ "wipLimit": 3 }
```

Response `200 OK`: the updated member.
```json
{ "id": 1, "name": "Ada Lovelace", "email": "ada@example.com", "wipLimit": 3 }
```

Errors:
- `400` `VALIDATION_FAILED` (`field` is `wipLimit`) missing, not a whole number, or outside 1 to 20.
- `404` `NOT_FOUND` member does not exist.
## Tasks

### POST /tasks

Create a task. It starts as `TODO` without an assignee. `description` is optional.

Request:
```json
{ "title": "Write docs", "description": "Optional details", "dueDate": "2026-12-31T17:00:00Z", "priority": "HIGH" }
```

Response `201 Created`:
```json
{
  "id": 1,
  "title": "Write docs",
  "description": "Optional details",
  "status": "TODO",
  "assignee": null,
  "dueDate": "2026-12-31T17:00:00Z",
  "overdue": false,
  "createdAt": "2026-12-03T08:51:59.450Z",
  "completedAt": null,
  "priority": "HIGH"
}
```

Errors: `400` (blank title, unknown `priority`: `MALFORMED_REQUEST`, `description` longer than 2,000 characters, or `dueDate` in the past: `VALIDATION_FAILED`, `field` is `dueDate`; a `dueDate` that is not a valid instant is `MALFORMED_REQUEST`). `priority` is optional (`LOW`, `MEDIUM` or `HIGH`) and defaults to `MEDIUM`.

Every task response has `priority` (`LOW`, `MEDIUM` or `HIGH`); tasks that existed before priorities count as `MEDIUM`. `dueDate` is an optional ISO-8601 instant that must not be before the current time of the application's clock; missing is returned as `null` in task responses. `description` is optional; empty or missing is returned as `null`.

Every task response has `completedAt`: the instant (from the application's clock) at which the task moved to `DONE`, or `null` if it is not done. It is set once, never changes while the task stays `DONE` (`DONE` tasks are frozen), is cleared when the task is reopened (`POST /tasks/{id}/reopen`), and is `null` for tasks that were already `DONE` before this field existed.

### GET /tasks

List tasks. Optional query parameter `status` (`TODO`, `IN_PROGRESS` or `DONE`) returns only the tasks in that status; without it all tasks are returned. Optional query parameter `assigneeId` (a member id) returns only the tasks assigned to that member. Both filters can be combined; tasks must match both. Optional query parameter `unassigned` (`true`) returns only tasks that have no assignee; it can be combined with `status` but not with `assigneeId` (`unassigned=false` is the same as omitting it). Task objects are unchanged by the filters.

Optional query parameter `overdue` (`true`) returns only overdue tasks: those with a due date earlier than today (before the start of the current UTC day on the application's clock) that are not `DONE`. It can be combined with all other filters; `overdue=false` is the same as omitting it. Tasks without a due date are never overdue.

Optional query parameter `priority` (`LOW`, `MEDIUM` or `HIGH`) returns only tasks with that priority. It can be combined with all other filters; all given filters must match. An unknown value gives `400` `INVALID_PARAMETER` (`field` is `priority`).

Optional query parameter `sort` (`dueDate`, `priority` or `createdAt`, case-insensitive) orders the result; optional `direction` (`asc` or `desc`, default `asc`, also case-insensitive) sets the direction. The default is `createdAt` ascending (oldest first). With `sort=dueDate`, tasks without a due date always come last, in either direction. `priority` orders `LOW` < `MEDIUM` < `HIGH` (tasks stored without a priority count as `MEDIUM`); ties (and equal due dates) are broken by creation time, oldest first, regardless of direction. Sorting is applied after all filters. An unknown `sort` or `direction` (including an empty value) gives `400` `INVALID_PARAMETER` (`field` is `sort` or `direction`).

Optional query parameter `search` returns only tasks whose title or description contains the given text, ignoring letter case (the text is matched literally, so `%` and `_` have no special meaning). Blank text is the same as omitting it. It can be combined with all other filters and with sorting; a search with no matches gives `200` with an empty array.

Examples: `GET /tasks?search=docs&status=TODO`, `GET /tasks?sort=dueDate&direction=desc`, `GET /tasks?priority=HIGH`, `GET /tasks?priority=HIGH&status=TODO`, `GET /tasks?overdue=true`, `GET /tasks?overdue=true&assigneeId=1`, `GET /tasks?status=DONE`, `GET /tasks?unassigned=true&status=TODO`, `GET /tasks?assigneeId=1&status=IN_PROGRESS`

Response `200 OK`: an array of task objects as shown above (empty if none match).

Errors: `400` `INVALID_PARAMETER` (`field` is `status`) if the status is not one of the known values, or if `assigneeId` is not a number (`field` is `assigneeId`).

`400` `INVALID_PARAMETER` (`field` is `unassigned`) if `unassigned=true` is combined with `assigneeId`, or if `unassigned` is not a boolean. `400` `INVALID_PARAMETER` (`field` is `overdue`) if `overdue` is not a boolean.

`404` `NOT_FOUND` (`field` is `assigneeId`) if no member has that id. A member with no tasks gives `200` with an empty array.

### GET /tasks/{id}

Response `200 OK`:
```json
{
  "id": 1,
  "title": "Write docs",
  "description": "Optional details",
  "status": "IN_PROGRESS",
  "assignee": { "id": 1, "name": "Ada Lovelace", "email": "ada@example.com", "wipLimit": 5 },
  "dueDate": null,
  "overdue": false,
  "createdAt": "2026-12-03T08:51:59.450Z",
  "completedAt": null,
  "priority": "MEDIUM"
}
```

Errors: `404` if the task does not exist, `400` if `id` is not a number.

### PUT /tasks/{id}/title

Change a task's title. Status and assignee are not affected.

Request:
```json
{ "title": "Write the docs" }
```

Response `200 OK`: the updated task.

Errors:
- `400` `VALIDATION_FAILED` (`field` is `title`) missing or blank title.
- `400` `INVALID_PARAMETER` (`field` is `id`) if `id` is not a number.
- `404` task does not exist.
- `409` `TASK_ALREADY_DONE` when the task is `DONE` (frozen).

### PUT /tasks/{id}/description

Set or change a task's description (max 2,000 characters). An empty or null description clears it (returned as `null`).

Request:
```json
{ "description": "Longer details of the work" }
```

Response `200 OK`: the updated task.

Errors:
- `400` `VALIDATION_FAILED` (`field` is `description`) longer than 2,000 characters.
- `404` task does not exist.
- `409` `TASK_ALREADY_DONE` when the task is `DONE` (frozen).

### PUT /tasks/{id}/due-date

Set or change a task's due date. A `null` due date removes it. The date must not be before the current time of the application's clock.

Request:
```json
{ "dueDate": "2026-12-31T17:00:00Z" }
```

Response `200 OK`: the updated task.

Errors:
- `400` `VALIDATION_FAILED` (`field` is `dueDate`) date in the past; `400` `MALFORMED_REQUEST` if not a valid instant or the body is missing.
- `404` task does not exist.
- `409` `TASK_ALREADY_DONE` when the task is `DONE` (frozen).

### DELETE /tasks/{id}/due-date

Remove a task's due date (accepted if there is none).

Response `200 OK`: the updated task (`"dueDate": null`).

Errors:
- `404` task does not exist.
- `409` `TASK_ALREADY_DONE` when the task is `DONE`.
### PUT /tasks/{id}/priority

Change a task's priority on its own.

Request:
```json
{ "priority": "LOW" }
```

Response `200 OK`: the updated task (`"priority": "LOW"`).

Errors:
- `400` `VALIDATION_FAILED` (`field` is `priority`) missing priority; `400` `MALFORMED_REQUEST` unknown priority.
- `404` `NOT_FOUND` task does not exist.
- `409` `TASK_ALREADY_DONE` when the task is `DONE` (frozen).

### PUT /tasks/{id}/status

Change a task's status.

Request:
```json
{ "status": "IN_PROGRESS" }
```

Response `200 OK`: the updated task.

Errors:
- `400` missing or unknown status.
- `404` task does not exist.
- `409` `TASK_NOT_ASSIGNED` when moving to `IN_PROGRESS` or `DONE` without an assignee.
- `409` `TASK_ALREADY_DONE` when the task is already `DONE`.
- `409` `WIP_LIMIT_REACHED` when moving to `IN_PROGRESS` and the assignee already has as many tasks `IN_PROGRESS` as their `wipLimit`.

### POST /tasks/{id}/reopen

Reopen a `DONE` task. It moves back to `TODO` and `completedAt` becomes `null`; assignee, title, description, priority and due date are kept. No request body. All normal rules apply again afterwards (e.g. the WIP limit when it is later moved to `IN_PROGRESS`).

Response `200 OK`: the updated task.

Errors:
- `404` `NOT_FOUND` task does not exist.
- `409` `TASK_NOT_DONE` the task is not `DONE`.
- `400` `INVALID_PARAMETER` (`field` is `id`) if `id` is not a number.

### PUT /tasks/{id}/assignee

Assign a task to a member (replaces any previous assignee).

Request:
```json
{ "memberId": 1 }
```

Response `200 OK`: the updated task.

Errors:
- `400` missing `memberId`.
- `404` task does not exist, or member does not exist (`field` is `memberId`).
- `409` `TASK_ALREADY_DONE` when the task is already `DONE`.
- `409` `WIP_LIMIT_REACHED` when the task is `IN_PROGRESS` and the new assignee already has as many tasks `IN_PROGRESS` as their `wipLimit`.

### DELETE /tasks/{id}/assignee

Unassign a task, returning it to having no assignee. Unassigning a task that has no assignee is accepted and changes nothing.

Response `200 OK`: the updated task (`"assignee": null`).

Errors:
- `404` task does not exist.
- `400` if `id` is not a number.
- `409` `TASK_IN_PROGRESS` when the task is `IN_PROGRESS` (in-progress work must have an owner).
- `409` `TASK_ALREADY_DONE` when the task is `DONE`.

## Comments

### POST /tasks/{id}/comments

Add a comment to a task. Allowed for any task, including `DONE` ones (a comment does not change the task). Comments cannot be edited or deleted.

Request:
```json
{ "authorId": 1, "text": "Looks good to me" }
```

Response `201 Created`:
```json
{
  "id": 1,
  "taskId": 1,
  "author": { "id": 1, "name": "Ada Lovelace", "email": "ada@example.com", "wipLimit": 5 },
  "text": "Looks good to me",
  "createdAt": "2026-12-03T08:51:59.450Z"
}
```

`createdAt` comes from the application's clock.

Errors:
- `400` `VALIDATION_FAILED` (`field` is `authorId`) missing; (`field` is `text`) missing, blank or longer than 1,000 characters.
- `400` `INVALID_PARAMETER` (`field` is `id`) if `id` is not a number; `400` `MALFORMED_REQUEST` if the body is missing or not valid JSON.
- `404` `NOT_FOUND` task does not exist, or author does not exist (`field` is `authorId`).

### GET /tasks/{id}/comments

List a task's comments, oldest first (by creation time, then by id). Response `200 OK`: an array of comment objects as above (empty if none). Works for any task, including `DONE` ones.

Errors: `404` `NOT_FOUND` task does not exist; `400` `INVALID_PARAMETER` (`field` is `id`) if `id` is not a number.

## Reports

### GET /reports/task-counts

Read-only overview of how work is distributed, always computed from current data. Optional query parameter `assigneeId` limits the report to that member's tasks (then `unassigned` is always 0).

Response `200 OK`:
```json
{ "byStatus": { "TODO": 3, "IN_PROGRESS": 1, "DONE": 0 }, "unassigned": 2, "overdue": 1 }
```

`byStatus` always contains every status, with 0 when there are no tasks. `overdue` uses the same definition as `GET /tasks?overdue=true`.

Errors: `400` `INVALID_PARAMETER` if `assigneeId` is not a number; `404` `NOT_FOUND` (`field` is `assigneeId`) if no member has that id.

### GET /reports/member-workload

Read-only report of how much work each member currently carries, computed from current data. Every member appears, with zeros if they have no tasks. Members are ordered by `open` (highest first), then by name (case-insensitive), then by id.

Response `200 OK`:
```json
[
  { "memberId": 2, "name": "Bob", "open": 2, "done": 1 },
  { "memberId": 1, "name": "Ada Lovelace", "open": 0, "done": 0 }
]
```

`open` is the number of the member's `TODO` and `IN_PROGRESS` tasks; `done` is the number of their `DONE` tasks. Tasks without an assignee are not counted.

### GET /reports/overdue-by-member

Read-only report of who is carrying late work, computed from current data. Every member appears, with `overdue` 0 if they have none. A task is overdue by the same definition as `GET /tasks?overdue=true`. Members are ordered by `overdue` (highest first), then by name (case-insensitive), then by id. Overdue tasks with no assignee are not attributed to any member; their count is `unassignedOverdue`.

Response `200 OK`:
```json
{
  "members": [
    { "memberId": 2, "name": "Bob", "overdue": 2 },
    { "memberId": 1, "name": "Ada Lovelace", "overdue": 0 }
  ],
  "unassignedOverdue": 1
}
```

### GET /reports/completed-tasks

Read-only report of how many tasks were completed per day, based on `completedAt` in UTC days. Required query parameters `start` and `end` are dates (`YYYY-MM-DD`), both inclusive. `end` must not be before `start`, and the range may not exceed 90 days (90 days inclusive of both ends). Optional `assigneeId` limits the report to that member's tasks. Every day in the range is listed, with `0` when nothing was completed. Tasks that are `DONE` without a `completedAt` (done before completion times were recorded) are not counted; reopened tasks are not counted either.

Example: `GET /reports/completed-tasks?start=2026-03-01&end=2026-03-03`

Response `200 OK`:
```json
{
  "start": "2026-03-01",
  "end": "2026-03-03",
  "total": 3,
  "days": [
    { "date": "2026-03-01", "completed": 2 },
    { "date": "2026-03-02", "completed": 0 },
    { "date": "2026-03-03", "completed": 1 }
  ]
}
```

Errors:
- `400` `INVALID_PARAMETER` (`field` is `start` or `end`) missing or not a valid date; (`field` is `end`) before `start` or range longer than 90 days; (`field` is `assigneeId`) not a number.
- `404` `NOT_FOUND` (`field` is `assigneeId`) if no member has that id.

## Error envelope

Every error response has this shape:

```json
{ "code": "VALIDATION_FAILED", "message": "Field 'title' must not be blank.", "field": "title" }
```

- `code`: short machine-readable string.
- `message`: readable sentence.
- `field`: the offending request field, or `null` when no single field is to blame.

| Status | Code | Meaning |
|--------|------|---------|
| 400 | `VALIDATION_FAILED` | A request field failed validation (`field` is set). |
| 400 | `MALFORMED_REQUEST` | Body missing, not valid JSON, or has an invalid value such as an unknown status. |
| 400 | `INVALID_PARAMETER` | A path or query parameter has the wrong type or an unknown value (`field` is the parameter name, e.g. `id`, or `status` on `GET /tasks`). |
| 404 | `NOT_FOUND` | The task or member does not exist. |
| 409 | `EMAIL_TAKEN` | A member with that email already exists. |
| 409 | `TASK_NOT_ASSIGNED` | The task needs an assignee for that status. |
| 409 | `TASK_IN_PROGRESS` | The task is `IN_PROGRESS` and cannot be unassigned. |
| 409 | `WIP_LIMIT_REACHED` | The member already has as many tasks `IN_PROGRESS` as their `wipLimit`. |
| 409 | `TASK_NOT_DONE` | The task is not `DONE` and cannot be reopened. |
| 409 | `TASK_ALREADY_DONE` | The task is `DONE` and can no longer be changed. |
| 409 | `CONFLICT` | Other conflict with existing data (for example a concurrent update of the same task). |

Requests to unknown routes also use the envelope: `404 NOT_FOUND`, `405 METHOD_NOT_ALLOWED`, `415 UNSUPPORTED_MEDIA_TYPE`, and `500 INTERNAL_ERROR` for unexpected failures.


Note: `GET /members/{id}` returns exactly the fields of a `GET /members` list entry, and the 404 / 400 errors use the error envelope above.
