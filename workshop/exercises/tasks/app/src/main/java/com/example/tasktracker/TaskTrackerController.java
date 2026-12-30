package com.example.tasktracker;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(produces = "application/json")
@Transactional
public class TaskTrackerController {

    public record CreateMemberRequest(@NotBlank String name, @NotBlank @Email String email) {
    }

    public record ChangeNameRequest(@NotBlank String name) {
    }

    public record ChangeEmailRequest(@NotBlank @Email String email) {
    }

    public record ChangeWipLimitRequest(JsonNode wipLimit) {
    }

    public record CreateTaskRequest(@NotBlank String title, @Size(max = 2000) String description,
            Instant dueDate, TaskPriority priority) {
    }

    public record ChangePriorityRequest(@NotNull TaskPriority priority) {
    }

    public record RenameTaskRequest(@NotBlank String title) {
    }

    public record ChangeDescriptionRequest(@Size(max = 2000) String description,
            Instant dueDate) {
    }

    public record ChangeDueDateRequest(Instant dueDate) {
    }

    public record ChangeStatusRequest(@NotNull TaskStatus status) {
    }

    public record AssignRequest(@NotNull Long memberId) {
    }

    public record TaskResponse(Long id, String title, String description, TaskStatus status,
            TaskPriority priority, Member assignee, Instant dueDate, boolean overdue, Instant createdAt,
            Instant completedAt) {
    }

    public record AddCommentRequest(@NotNull Long authorId, @NotBlank @Size(max = 1000) String text) {
    }

    public record CommentResponse(Long id, Long taskId, Member author, String text, Instant createdAt) {
    }

    public record TaskCountsReport(Map<TaskStatus, Long> byStatus, long unassigned, long overdue) {
    }

    public record MemberWorkload(Long memberId, String name, long open, long done) {
    }

    public record MemberOverdue(Long memberId, String name, long overdue) {
    }

    public record OverdueByMemberReport(List<MemberOverdue> members, long unassignedOverdue) {
    }

    public record DailyCompleted(LocalDate date, long completed) {
    }

    public record CompletedTasksReport(LocalDate start, LocalDate end, long total, List<DailyCompleted> days) {
    }

    private static final int MAX_REPORT_DAYS = 90;

    private final MemberRepository members;
    private final TaskRepository tasks;
    private final TaskCommentRepository comments;
    private final Clock clock;

    public TaskTrackerController(MemberRepository members, TaskRepository tasks,
            TaskCommentRepository comments, Clock clock) {
        this.members = members;
        this.tasks = tasks;
        this.comments = comments;
        this.clock = clock;
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    public Member createMember(@Valid @RequestBody CreateMemberRequest request) {
        if (members.existsByEmailIgnoreCase(request.email())) {
            throw ApiException.conflict("EMAIL_TAKEN",
                    "A member with email " + request.email() + " already exists.", "email");
        }
        return members.save(new Member(request.name(), request.email()));
    }

    @GetMapping("/members")
    @Transactional(readOnly = true)
    public List<Member> listMembers() {
        return members.findAll();
    }

    @GetMapping("/members/{id}")
    @Transactional(readOnly = true)
    public Member getMember(@PathVariable Long id) {
        return members.findById(id).orElseThrow(() -> ApiException.notFound("Member", id, null));
    }

    @PutMapping("/members/{id}/name")
    public Member changeMemberName(@PathVariable Long id, @Valid @RequestBody ChangeNameRequest request) {
        Member member = members.findById(id).orElseThrow(() -> ApiException.notFound("Member", id, null));
        member.setName(request.name());
        return member;
    }

    @PutMapping("/members/{id}/email")
    public Member changeMemberEmail(@PathVariable Long id, @Valid @RequestBody ChangeEmailRequest request) {
        Member member = members.findById(id).orElseThrow(() -> ApiException.notFound("Member", id, null));
        if (members.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw ApiException.conflict("EMAIL_TAKEN",
                    "A member with email " + request.email() + " already exists.", "email");
        }
        member.setEmail(request.email());
        return member;
    }

    @PutMapping("/members/{id}/wip-limit")
    public Member changeMemberWipLimit(@PathVariable Long id, @RequestBody ChangeWipLimitRequest request) {
        Member member = members.findById(id).orElseThrow(() -> ApiException.notFound("Member", id, null));
        JsonNode value = request.wipLimit();
        if (value == null || !value.isIntegralNumber() || !value.canConvertToInt()
                || value.intValue() < Member.MIN_WIP_LIMIT || value.intValue() > Member.MAX_WIP_LIMIT) {
            throw ApiException.badRequest("VALIDATION_FAILED", "Field 'wipLimit' must be a whole number between "
                    + Member.MIN_WIP_LIMIT + " and " + Member.MAX_WIP_LIMIT + ".", "wipLimit");
        }
        member.setWipLimit(value.intValue());
        return member;
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse createTask(@Valid @RequestBody CreateTaskRequest request) {
        requireNotPast(request.dueDate());
        Task task = new Task(request.title(), Instant.now(clock));
        task.setDescription(request.description());
        task.setDueDate(request.dueDate());
        task.setPriority(request.priority());
        return toResponse(tasks.save(task));
    }

    @GetMapping("/tasks")
    @Transactional(readOnly = true)
    public List<TaskResponse> listTasks(@RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) Boolean unassigned,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction) {
        String sortKey = sort == null ? "createdat" : sort.toLowerCase();
        if (!List.of("createdat", "duedate", "priority").contains(sortKey)) {
            throw ApiException.badRequest("INVALID_PARAMETER",
                    "Parameter 'sort' must be one of dueDate, priority, createdAt.", "sort");
        }
        boolean descending;
        if (direction == null || direction.equalsIgnoreCase("asc")) {
            descending = false;
        } else if (direction.equalsIgnoreCase("desc")) {
            descending = true;
        } else {
            throw ApiException.badRequest("INVALID_PARAMETER",
                    "Parameter 'direction' must be one of asc, desc.", "direction");
        }
        List<Task> found;
        if (Boolean.TRUE.equals(unassigned)) {
            if (assigneeId != null) {
                throw ApiException.badRequest("INVALID_PARAMETER",
                        "Parameters 'unassigned' and 'assigneeId' cannot be combined.", "unassigned");
            }
            found = status == null ? tasks.findByAssigneeIsNull() : tasks.findByAssigneeIsNullAndStatus(status);
        } else if (assigneeId != null) {
            members.findById(assigneeId).orElseThrow(() -> ApiException.notFound("Member", assigneeId, "assigneeId"));
            found = status == null ? tasks.findByAssigneeId(assigneeId)
                    : tasks.findByAssigneeIdAndStatus(assigneeId, status);
        } else {
            found = status == null ? tasks.findAll() : tasks.findByStatus(status);
        }
        if (Boolean.TRUE.equals(overdue)) {
            Instant startOfToday = startOfToday();
            found = found.stream().filter(task -> task.isOverdue(startOfToday)).toList();
        }
        if (priority != null) {
            found = found.stream().filter(task -> task.getPriority() == priority).toList();
        }
        if (search != null && !search.isBlank()) {
            String needle = search.toLowerCase();
            found = found.stream()
                    .filter(task -> task.getTitle().toLowerCase().contains(needle)
                            || (task.getDescription() != null && task.getDescription().toLowerCase().contains(needle)))
                    .toList();
        }
        Comparator<Task> byCreation = Comparator.comparing(Task::getCreatedAt)
                .thenComparing(Task::getId, Comparator.nullsLast(Comparator.naturalOrder()));
        Comparator<Task> order;
        switch (sortKey) {
            case "duedate" -> {
                Comparator<Instant> due = descending ? Comparator.<Instant>reverseOrder()
                        : Comparator.<Instant>naturalOrder();
                order = Comparator.comparing(Task::getDueDate, Comparator.nullsLast(due)).thenComparing(byCreation);
            }
            case "priority" -> {
                Comparator<TaskPriority> prio = descending ? Comparator.<TaskPriority>reverseOrder()
                        : Comparator.<TaskPriority>naturalOrder();
                order = Comparator.comparing(Task::getPriority, prio).thenComparing(byCreation);
            }
            default -> order = descending ? byCreation.reversed() : byCreation;
        }
        return found.stream().sorted(order).map(this::toResponse).toList();
    }

    @GetMapping("/reports/task-counts")
    @Transactional(readOnly = true)
    public TaskCountsReport taskCounts(@RequestParam(required = false) Long assigneeId) {
        List<Task> found;
        if (assigneeId != null) {
            members.findById(assigneeId).orElseThrow(() -> ApiException.notFound("Member", assigneeId, "assigneeId"));
            found = tasks.findByAssigneeId(assigneeId);
        } else {
            found = tasks.findAll();
        }
        Map<TaskStatus, Long> byStatus = new EnumMap<>(TaskStatus.class);
        for (TaskStatus s : TaskStatus.values()) {
            byStatus.put(s, 0L);
        }
        Instant startOfToday = startOfToday();
        long unassigned = 0;
        long overdue = 0;
        for (Task t : found) {
            byStatus.merge(t.getStatus(), 1L, Long::sum);
            if (!t.isAssigned()) {
                unassigned++;
            }
            if (t.isOverdue(startOfToday)) {
                overdue++;
            }
        }
        return new TaskCountsReport(byStatus, unassigned, overdue);
    }

    @GetMapping("/reports/member-workload")
    @Transactional(readOnly = true)
    public List<MemberWorkload> memberWorkload() {
        Map<Long, long[]> counts = new HashMap<>();
        for (Task t : tasks.findAll()) {
            if (t.getAssignee() == null) {
                continue;
            }
            long[] c = counts.computeIfAbsent(t.getAssignee().getId(), k -> new long[2]);
            if (t.isDone()) {
                c[1]++;
            } else {
                c[0]++;
            }
        }
        return members.findAll().stream()
                .map(m -> {
                    long[] c = counts.getOrDefault(m.getId(), new long[2]);
                    return new MemberWorkload(m.getId(), m.getName(), c[0], c[1]);
                })
                .sorted(Comparator.comparingLong(MemberWorkload::open).reversed()
                        .thenComparing(MemberWorkload::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(MemberWorkload::memberId))
                .toList();
    }

    @GetMapping("/reports/overdue-by-member")
    @Transactional(readOnly = true)
    public OverdueByMemberReport overdueByMember() {
        Instant startOfToday = startOfToday();
        Map<Long, Long> counts = new HashMap<>();
        long unassignedOverdue = 0;
        for (Task t : tasks.findAll()) {
            if (!t.isOverdue(startOfToday)) {
                continue;
            }
            if (t.getAssignee() == null) {
                unassignedOverdue++;
            } else {
                counts.merge(t.getAssignee().getId(), 1L, Long::sum);
            }
        }
        List<MemberOverdue> rows = members.findAll().stream()
                .map(m -> new MemberOverdue(m.getId(), m.getName(), counts.getOrDefault(m.getId(), 0L)))
                .sorted(Comparator.comparingLong(MemberOverdue::overdue).reversed()
                        .thenComparing(MemberOverdue::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(MemberOverdue::memberId))
                .toList();
        return new OverdueByMemberReport(rows, unassignedOverdue);
    }

    @GetMapping("/reports/completed-tasks")
    @Transactional(readOnly = true)
    public CompletedTasksReport completedTasks(@RequestParam(required = false) String start,
            @RequestParam(required = false) String end,
            @RequestParam(required = false) Long assigneeId) {
        LocalDate startDate = parseDate("start", start);
        LocalDate endDate = parseDate("end", end);
        if (endDate.isBefore(startDate)) {
            throw ApiException.badRequest("INVALID_PARAMETER", "Parameter 'end' must not be before 'start'.", "end");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) + 1 > MAX_REPORT_DAYS) {
            throw ApiException.badRequest("INVALID_PARAMETER",
                    "The range between 'start' and 'end' may not exceed " + MAX_REPORT_DAYS + " days.", "end");
        }
        List<Task> found;
        if (assigneeId != null) {
            members.findById(assigneeId).orElseThrow(() -> ApiException.notFound("Member", assigneeId, "assigneeId"));
            found = tasks.findByAssigneeId(assigneeId);
        } else {
            found = tasks.findAll();
        }
        Map<LocalDate, Long> perDay = new HashMap<>();
        for (Task t : found) {
            if (t.getStatus() == TaskStatus.DONE && t.getCompletedAt() != null) {
                perDay.merge(t.getCompletedAt().atZone(ZoneOffset.UTC).toLocalDate(), 1L, Long::sum);
            }
        }
        List<DailyCompleted> days = startDate.datesUntil(endDate.plusDays(1))
                .map(d -> new DailyCompleted(d, perDay.getOrDefault(d, 0L)))
                .toList();
        return new CompletedTasksReport(startDate, endDate, days.stream().mapToLong(DailyCompleted::completed).sum(),
                days);
    }

    private LocalDate parseDate(String name, String value) {
        if (value == null || value.isBlank()) {
            throw ApiException.badRequest("INVALID_PARAMETER", "Parameter '" + name + "' is required.", name);
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest("INVALID_PARAMETER",
                    "Parameter '" + name + "' must be a date like 2026-12-31.", name);
        }
    }

    private Instant startOfToday() {
        return LocalDate.now(clock.withZone(ZoneOffset.UTC)).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private TaskResponse toResponse(Task task) {
        return new TaskResponse(task.getId(), task.getTitle(), task.getDescription(), task.getStatus(),
                task.getPriority(), task.getAssignee(), task.getDueDate(), task.isOverdue(startOfToday()), task.getCreatedAt(),
                task.getCompletedAt());
    }

    @GetMapping("/tasks/{id}")
    @Transactional(readOnly = true)
    public TaskResponse getTask(@PathVariable Long id) {
        return toResponse(findTask(id));
    }

    @PutMapping("/tasks/{id}/title")
    public TaskResponse renameTask(@PathVariable Long id, @Valid @RequestBody RenameTaskRequest request) {
        Task task = findTask(id);
        requireNotDone(task);
        task.setTitle(request.title());
        return toResponse(task);
    }

    @PutMapping("/tasks/{id}/description")
    public TaskResponse changeDescription(@PathVariable Long id,
            @Valid @RequestBody ChangeDescriptionRequest request) {
        Task task = findTask(id);
        requireNotDone(task);
        task.setDescription(request.description());
        return toResponse(task);
    }

    @PutMapping("/tasks/{id}/due-date")
    public TaskResponse changeDueDate(@PathVariable Long id, @RequestBody ChangeDueDateRequest request) {
        Task task = findTask(id);
        requireNotDone(task);
        requireNotPast(request.dueDate());
        task.setDueDate(request.dueDate());
        return toResponse(task);
    }

    @DeleteMapping("/tasks/{id}/due-date")
    public TaskResponse removeDueDate(@PathVariable Long id) {
        Task task = findTask(id);
        requireNotDone(task);
        task.setDueDate(null);
        return toResponse(task);
    }

    @PutMapping("/tasks/{id}/priority")
    public TaskResponse changePriority(@PathVariable Long id, @Valid @RequestBody ChangePriorityRequest request) {
        Task task = findTask(id);
        requireNotDone(task);
        task.setPriority(request.priority());
        return toResponse(task);
    }

    @PutMapping("/tasks/{id}/status")
    public TaskResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatusRequest request) {
        Task task = findTask(id);
        requireNotDone(task);
        requireAssigneeToStart(task, request.status());
        if (request.status() == TaskStatus.IN_PROGRESS && task.getStatus() != TaskStatus.IN_PROGRESS) {
            requireCapacity(task.getAssignee());
        }
        task.setStatus(request.status());
        if (request.status() == TaskStatus.DONE) {
            task.setCompletedAt(Instant.now(clock));
        }
        return toResponse(task);
    }

    @PostMapping("/tasks/{id}/reopen")
    public TaskResponse reopen(@PathVariable Long id) {
        Task task = findTask(id);
        if (task.getStatus() != TaskStatus.DONE) {
            throw ApiException.conflict("TASK_NOT_DONE",
                    "Task " + task.getId() + " is not done and cannot be reopened.", null);
        }
        task.setStatus(TaskStatus.TODO);
        task.setCompletedAt(null);
        return toResponse(task);
    }

    @PutMapping("/tasks/{id}/assignee")
    public TaskResponse assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        Task task = findTask(id);
        requireNotDone(task);
        Member member = findMember(request.memberId());
        if (task.getStatus() == TaskStatus.IN_PROGRESS && !member.getId().equals(task.getAssignee().getId())) {
            requireCapacity(member);
        }
        task.setAssignee(member);
        return toResponse(task);
    }

    @DeleteMapping("/tasks/{id}/assignee")
    public TaskResponse unassign(@PathVariable Long id) {
        Task task = findTask(id);
        requireNotDone(task);
        if (task.getStatus() == TaskStatus.IN_PROGRESS) {
            throw ApiException.conflict("TASK_IN_PROGRESS",
                    "Task " + task.getId() + " is in progress and must keep its assignee.", null);
        }
        task.setAssignee(null);
        return toResponse(task);
    }

    @PostMapping("/tasks/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse addComment(@PathVariable Long id, @Valid @RequestBody AddCommentRequest request) {
        Task task = findTask(id);
        Member author = members.findById(request.authorId())
                .orElseThrow(() -> ApiException.notFound("Member", request.authorId(), "authorId"));
        return toResponse(comments.save(new TaskComment(task.getId(), author, request.text(), Instant.now(clock))));
    }

    @GetMapping("/tasks/{id}/comments")
    @Transactional(readOnly = true)
    public List<CommentResponse> listComments(@PathVariable Long id) {
        Task task = findTask(id);
        return comments.findByTaskIdOrderByCreatedAtAscIdAsc(task.getId()).stream().map(this::toResponse).toList();
    }

    private CommentResponse toResponse(TaskComment comment) {
        return new CommentResponse(comment.getId(), comment.getTaskId(), comment.getAuthor(), comment.getText(),
                comment.getCreatedAt());
    }

    private Task findTask(Long id) {
        return tasks.findById(id).orElseThrow(() -> ApiException.notFound("Task", id, null));
    }

    private Member findMember(Long id) {
        return members.findById(id).orElseThrow(() -> ApiException.notFound("Member", id, "memberId"));
    }

    private void requireNotDone(Task task) {
        if (task.isDone()) {
            throw ApiException.conflict("TASK_ALREADY_DONE",
                    "Task " + task.getId() + " is already done and can no longer be changed.", null);
        }
    }

    private void requireCapacity(Member member) {
        if (tasks.countByAssigneeIdAndStatus(member.getId(), TaskStatus.IN_PROGRESS) >= member.getWipLimit()) {
            throw ApiException.conflict("WIP_LIMIT_REACHED",
                    "Member " + member.getId() + " already has " + member.getWipLimit()
                            + " tasks in progress.",
                    null);
        }
    }

    private void requireNotPast(Instant dueDate) {
        if (dueDate != null && dueDate.isBefore(Instant.now(clock))) {
            throw ApiException.badRequest("VALIDATION_FAILED", "Field 'dueDate' must not be in the past.",
                    "dueDate");
        }
    }

    private void requireAssigneeToStart(Task task, TaskStatus newStatus) {
        if (newStatus != TaskStatus.TODO && !task.isAssigned()) {
            throw ApiException.conflict("TASK_NOT_ASSIGNED",
                    "Task " + task.getId() + " needs an assignee before it can be moved to " + newStatus + ".",
                    "status");
        }
    }
}
