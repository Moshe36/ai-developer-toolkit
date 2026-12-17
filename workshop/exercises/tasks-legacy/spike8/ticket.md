# Hand over a member's open tasks to another member

When someone goes on leave or leaves the team, an operator wants to move all of that person's open tasks to another member in a single step, instead of one by one.

## Business rules

- Open tasks are the ones that are not finished: those waiting to be started and those in progress. Finished tasks stay with their current owner.
- All open tasks of the source member move to the target member in one step, and the response tells the operator how many tasks were moved and which ones.
- The hand-over is all or nothing: if any one of the tasks cannot be moved, no task changes owner and the operator is told why.
- The target member must not end up carrying more in-progress work than they are allowed to. If taking over the source member's in-progress tasks would exceed that, nothing is moved.
- The source and the target must be two different members, and both must exist.
- If the source member has no open tasks, the request succeeds and says that zero tasks were moved.
- Apart from the owner, nothing about a moved task changes.

## API notes (agreed with frontend)

- POST /members/{id}/hand-over: the client sends `{"targetMemberId": 2}`, where `{id}` is the member whose open tasks are moved; it gets back `{"movedCount": 3, "tasks": [...]}` with the moved tasks.
