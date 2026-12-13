# Hand over a member's open work to a colleague

When someone goes on leave or leaves the team, an operator wants to move all of that person's open tasks to another member in one step, instead of reassigning them one by one.

## Business rules

- All tasks of the first member that are `TODO` or `IN_PROGRESS` are given to the second member. Tasks that are `DONE` stay with the first member.
- Moved tasks keep their status, title, description, priority and due date; only the assignee changes.
- The second member must be a different person than the first member.
- Both members must exist.
- Tasks that are `IN_PROGRESS` count toward the second member's WIP limit, together with the tasks they already have in progress. If the handover would take them over their limit, nothing is moved at all.
- The handover is all or nothing: either every open task is moved or none is.
- If the first member has no open tasks, the handover succeeds and reports that zero tasks were moved.
- The result tells the client how many tasks were moved and which ones.

## API notes (agreed with frontend)

- POST /members/{id}/handover: the client sends `{ "toMemberId": 2 }`, where `{id}` is the member giving up the tasks. It gets back `{ "fromMemberId": 1, "toMemberId": 2, "movedCount": 3, "taskIds": [4, 7, 9] }`.
