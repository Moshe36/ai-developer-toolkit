# Task Tracker Roadmap

## T01 Filter tasks by status

Goal: Let users list only the tasks in a given status, so a team can quickly see what is still open or already finished.

- Listing tasks accepts an optional status filter.
- Without a filter, all tasks are returned as today.
- An unknown status value is rejected as a malformed request (400).
- The filter only narrows the list; the task data returned is unchanged.

## T02 Filter tasks by assignee

Goal: Let users see the tasks that belong to a particular member, so each person can find their own work.

- Listing tasks accepts an optional assignee filter by member.
- It can be combined with the status filter; both must match.
- Filtering by a member that does not exist gives 404.
- A member with no tasks gives an empty list, not an error.

## T03 Show unassigned tasks

Goal: Let a lead find tasks that nobody owns yet so they can hand them out.

- Listing tasks can be limited to tasks with no assignee.
- This cannot be combined with filtering by a specific assignee; asking for both is a 400.
- It can be combined with the status filter.

## T04 Unassign a task

Goal: Allow a task to be released from its current assignee, for example when someone leaves it or is on holiday.

- An assigned task can be returned to having no assignee.
- A task that is `IN_PROGRESS` cannot be unassigned (409), because in-progress work must have an owner.
- A `DONE` task is frozen and cannot be unassigned (409).
- Unassigning a task that has no assignee is accepted and changes nothing.
- A task that does not exist gives 404.

## T05 Edit task title

Goal: Let users fix typos or sharpen the wording of a task after it was created.

- The title of an existing task can be changed.
- The new title must not be blank.
- A `DONE` task is frozen, so its title cannot be changed (409).
- Status and assignee are not affected.
- A task that does not exist gives 404.

## T06 Task descriptions

Goal: Let users add a longer description to a task so the details of the work are not squeezed into the title.

- A task may have an optional description, set when creating it or edited later.
- A description may be empty; tasks without one show no description.
- Descriptions have a maximum length of 2,000 characters; longer text is rejected (400).
- A `DONE` task's description cannot be edited (409).

## T07 Due dates

Goal: Let users set a deadline on a task so the team knows when work is expected to be finished.

- A task may have an optional due date, set at creation or changed later.
- A due date cannot be in the past at the moment it is set (400), based on the application's clock.
- The due date can be removed.
- A `DONE` task's due date cannot be changed (409).
- Task responses include the due date, or null when there is none.

## T08 Overdue tasks

Goal: Let users list tasks that have missed their due date so they can chase them.

- A task is overdue when it has a due date earlier than today and is not `DONE`.
- Tasks can be listed with an overdue-only option, combinable with the other filters.
- Tasks without a due date are never overdue.
- Task responses indicate whether the task is currently overdue.

## T09 Completion time

Goal: Record when a task was finished so teams can see how long work took.

- When a task moves to `DONE`, the moment is recorded using the application's clock.
- Task responses include the completion time, or null when not done.
- The completion time never changes afterwards, as `DONE` tasks are frozen.
- Tasks already done before this feature have no completion time.

## T10 Task counts report

Goal: Give managers a quick overview of how work is distributed.

- A report shows the number of tasks in each status, including statuses with zero tasks.
- It also shows the number of unassigned tasks and the number of overdue tasks.
- The report can be limited to a single member's tasks; an unknown member gives 404.
- The report is read-only and always reflects current data.

## T11 Member workload report

Goal: Help managers balance work by showing how much each person currently carries.

- For every member, the report shows the count of their `TODO` and `IN_PROGRESS` tasks and the count of `DONE` tasks.
- Members with no tasks still appear with zeros.
- Members are ordered by the number of open tasks, highest first, then by name.

## T12 Limit work in progress per member

Goal: Prevent people from being overloaded by capping how many tasks one member can have in progress at once.

- A member may have at most 5 tasks `IN_PROGRESS` at the same time.
- Moving a sixth task to `IN_PROGRESS` is refused with a 409 and a clear error code and message.
- Moving tasks to `DONE` or back to `TODO` frees capacity.
- Reassigning an in-progress task to a member already at the limit is also refused (409).
- Tasks in other statuses do not count toward the limit.
