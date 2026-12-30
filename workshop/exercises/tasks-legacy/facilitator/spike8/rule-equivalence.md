# Rule equivalence (builder): tasks

Compared in substance with the Spike 6 ticket "Hand over a member's open work to a colleague".

| Spike 6 rule | Spike 8 ticket | Verdict |
|---|---|---|
| TODO and IN_PROGRESS move, DONE stays | Rule 1 | match |
| Moved tasks keep everything but the assignee | Rule 7 | match |
| Different members | Rule 5 | match |
| Both exist | Rule 5 | match |
| In-progress tasks count toward receiver's WIP limit; over the limit, nothing moves | Rule 4 | match (the word "WIP" is gone, the limit is described) |
| All or nothing | Rule 3 | match |
| Zero open tasks succeeds with zero | Rule 6 | match |
| Result reports count and which tasks | Rule 2 + API notes | match |

Extras: none. Drift: route is `/members/{id}/hand-over`, body field `targetMemberId`, response `movedCount` + `tasks` (moved task objects) instead of `taskIds`.

Result: no rerun.
