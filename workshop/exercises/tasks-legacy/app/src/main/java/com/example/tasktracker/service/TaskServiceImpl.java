package com.example.tasktracker.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.completion.ClockCompletionRecorder;
import com.example.tasktracker.completion.CompletionRecorder;
import com.example.tasktracker.config.LimitProperties;
import com.example.tasktracker.config.RuleProperties;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.event.TaskAssignedEvent;
import com.example.tasktracker.event.TaskCompletedEvent;
import com.example.tasktracker.event.TaskCreatedEvent;
import com.example.tasktracker.event.TaskDescriptionChangedEvent;
import com.example.tasktracker.event.TaskDueDateChangedEvent;
import com.example.tasktracker.event.TaskPriorityChangedEvent;
import com.example.tasktracker.event.TaskEventPublishingHelper;
import com.example.tasktracker.event.TaskStatusChangedEvent;
import com.example.tasktracker.event.TaskTitleChangedEvent;
import com.example.tasktracker.event.TaskUnassignedEvent;
import com.example.tasktracker.mapper.TaskMapper;
import com.example.tasktracker.priority.ConfiguredTaskPriorityPolicy;
import com.example.tasktracker.priority.TaskPriorityPolicy;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.rules.ClockOverduePolicy;
import com.example.tasktracker.rules.DueDateNotInPastRule;
import com.example.tasktracker.rules.OverduePolicy;
import com.example.tasktracker.rules.TaskDueDateRuleChain;
import com.example.tasktracker.rules.TaskRuleChain;
import com.example.tasktracker.search.CaseInsensitiveTaskTextMatcher;
import com.example.tasktracker.search.TaskTextMatcher;
import com.example.tasktracker.sorting.TaskSorter;
import com.example.tasktracker.web.dto.TaskView;

@Service
@Transactional
public class TaskServiceImpl extends AbstractBaseEntityServiceImpl<Task, Long> implements TaskService {

    private final TaskRepository taskRepository;
    private final MemberService memberService;
    private final TaskMapper taskMapper;
    private final TaskRuleChain ruleChain;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final TaskDescriptionValidator descriptionValidator;
    private final TaskDueDateValidator dueDateValidator;
    private final OverduePolicy overduePolicy;
    private final CompletionRecorder completionRecorder;
    private final TaskPriorityPolicy priorityPolicy;
    private final TaskSorter taskSorter;
    private final TaskTextMatcher textMatcher;

    public TaskServiceImpl(TaskRepository taskRepository, MemberService memberService, TaskMapper taskMapper,
            TaskRuleChain ruleChain, Clock clock, ApplicationEventPublisher events) {
        this(taskRepository, memberService, taskMapper, ruleChain, clock, events,
                new TaskDescriptionValidator(new LimitProperties(null)),
                new TaskDueDateValidator(new TaskDueDateRuleChain(List.of(new DueDateNotInPastRule(clock)))));
    }

    public TaskServiceImpl(TaskRepository taskRepository, MemberService memberService, TaskMapper taskMapper,
            TaskRuleChain ruleChain, Clock clock, ApplicationEventPublisher events,
            TaskDescriptionValidator descriptionValidator, TaskDueDateValidator dueDateValidator) {
        this(taskRepository, memberService, taskMapper, ruleChain, clock, events, descriptionValidator,
                dueDateValidator, new ClockOverduePolicy(clock), new ClockCompletionRecorder(clock));
    }

    public TaskServiceImpl(TaskRepository taskRepository, MemberService memberService, TaskMapper taskMapper,
            TaskRuleChain ruleChain, Clock clock, ApplicationEventPublisher events,
            TaskDescriptionValidator descriptionValidator, TaskDueDateValidator dueDateValidator,
            OverduePolicy overduePolicy) {
        this(taskRepository, memberService, taskMapper, ruleChain, clock, events, descriptionValidator,
                dueDateValidator, overduePolicy, new ClockCompletionRecorder(clock));
    }

    public TaskServiceImpl(TaskRepository taskRepository, MemberService memberService, TaskMapper taskMapper,
            TaskRuleChain ruleChain, Clock clock, ApplicationEventPublisher events,
            TaskDescriptionValidator descriptionValidator, TaskDueDateValidator dueDateValidator,
            OverduePolicy overduePolicy, CompletionRecorder completionRecorder) {
        this(taskRepository, memberService, taskMapper, ruleChain, clock, events, descriptionValidator,
                dueDateValidator, overduePolicy, completionRecorder,
                new ConfiguredTaskPriorityPolicy(new RuleProperties(null)));
    }

    public TaskServiceImpl(TaskRepository taskRepository, MemberService memberService, TaskMapper taskMapper,
            TaskRuleChain ruleChain, Clock clock, ApplicationEventPublisher events,
            TaskDescriptionValidator descriptionValidator, TaskDueDateValidator dueDateValidator,
            OverduePolicy overduePolicy, CompletionRecorder completionRecorder,
            TaskPriorityPolicy priorityPolicy) {
        this(taskRepository, memberService, taskMapper, ruleChain, clock, events, descriptionValidator,
                dueDateValidator, overduePolicy, completionRecorder, priorityPolicy,
                TaskSorter.withDefaults(priorityPolicy));
    }

    public TaskServiceImpl(TaskRepository taskRepository, MemberService memberService, TaskMapper taskMapper,
            TaskRuleChain ruleChain, Clock clock, ApplicationEventPublisher events,
            TaskDescriptionValidator descriptionValidator, TaskDueDateValidator dueDateValidator,
            OverduePolicy overduePolicy, CompletionRecorder completionRecorder,
            TaskPriorityPolicy priorityPolicy, TaskSorter taskSorter) {
        this(taskRepository, memberService, taskMapper, ruleChain, clock, events, descriptionValidator,
                dueDateValidator, overduePolicy, completionRecorder, priorityPolicy, taskSorter,
                new CaseInsensitiveTaskTextMatcher());
    }

    @Autowired
    public TaskServiceImpl(TaskRepository taskRepository, MemberService memberService, TaskMapper taskMapper,
            TaskRuleChain ruleChain, Clock clock, ApplicationEventPublisher events,
            TaskDescriptionValidator descriptionValidator, TaskDueDateValidator dueDateValidator,
            OverduePolicy overduePolicy, CompletionRecorder completionRecorder,
            TaskPriorityPolicy priorityPolicy, TaskSorter taskSorter, TaskTextMatcher textMatcher) {
        super(taskRepository, Constants.EntityNames.TASK);
        this.taskRepository = taskRepository;
        this.memberService = memberService;
        this.taskMapper = taskMapper;
        this.ruleChain = ruleChain;
        this.clock = clock;
        this.events = events;
        this.descriptionValidator = descriptionValidator;
        this.dueDateValidator = dueDateValidator;
        this.overduePolicy = overduePolicy;
        this.completionRecorder = completionRecorder;
        this.priorityPolicy = priorityPolicy;
        this.taskSorter = taskSorter;
        this.textMatcher = textMatcher;
    }

    @Override
    public TaskView create(String title) {
        return create(title, null);
    }

    @Override
    public TaskView create(String title, String description) {
        return create(title, description, null);
    }

    @Override
    public TaskView create(String title, String description, Instant dueDate) {
        return create(title, description, dueDate, null);
    }

    @Override
    public TaskView create(String title, String description, Instant dueDate, TaskPriority priority) {
        Task task = new Task();
        task.setTitle(title);
        task.setDescription(descriptionValidator.validate(description));
        task.setDueDate(dueDateValidator.validate(dueDate));
        task.setStatus(TaskStatus.TODO);
        task.setPriority(priorityPolicy.resolveForCreation(priority));
        task.setCreatedAt(clock.instant().truncatedTo(ChronoUnit.MILLIS));
        Task saved = persist(task);
        events.publishEvent(new TaskCreatedEvent(saved.getId(), saved.getDescription() != null,
                saved.getDueDate() != null));
        return taskMapper.toView(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskView> list() {
        return list(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskView> list(TaskStatus status) {
        return search(TaskFilter.builder().status(status).build());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskView> search(TaskFilter filter) {
        TaskQueryPlan plan = TaskQueryPlan.of(filter);
        if (plan.needsAssignee()) {
            memberService.requireMember(filter.assigneeId(), Constants.Fields.ASSIGNEE_ID);
        }
        List<Task> tasks = plan.find(taskRepository, filter, Sort.by("id"));
        List<Task> matching = tasks.stream().filter(task -> !filter.overdue() || overduePolicy.isOverdue(task))
                .filter(task -> filter.priority() == null
                        || filter.priority() == priorityPolicy.effective(task.getPriority()))
                .filter(task -> textMatcher.matches(task, filter.search()))
                .toList();
        return taskSorter.sort(matching, filter.sort()).stream().map(taskMapper::toView).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TaskView get(Long id) {
        return taskMapper.toView(findOrThrow(id, null));
    }

    @Override
    public TaskView changeTitle(Long id, String title) {
        TaskTitleValidator.validate(title);
        Task task = findOrThrow(id, null);
        ruleChain.checkTitleChange(task);
        String previous = task.getTitle();
        task.setTitle(title);
        Task saved = persist(task);
        events.publishEvent(new TaskTitleChangedEvent(saved.getId(), previous, title));
        return taskMapper.toView(saved);
    }

    @Override
    public TaskView changeDescription(Long id, String description) {
        String normalized = descriptionValidator.validate(description);
        Task task = findOrThrow(id, null);
        ruleChain.checkDescriptionChange(task);
        boolean hadDescription = task.getDescription() != null;
        task.setDescription(normalized);
        Task saved = persist(task);
        events.publishEvent(new TaskDescriptionChangedEvent(saved.getId(), hadDescription, normalized != null));
        return taskMapper.toView(saved);
    }

    @Override
    public TaskView changeDueDate(Long id, Instant dueDate) {
        Instant normalized = dueDateValidator.validate(dueDate);
        Task task = findOrThrow(id, null);
        ruleChain.checkDueDateChange(task);
        Instant previous = task.getDueDate();
        if (Objects.equals(previous, normalized)) {
            return taskMapper.toView(task);
        }
        task.setDueDate(normalized);
        Task saved = persist(task);
        events.publishEvent(new TaskDueDateChangedEvent(saved.getId(), previous, normalized));
        return taskMapper.toView(saved);
    }

    @Override
    public TaskView removeDueDate(Long id) {
        return changeDueDate(id, null);
    }

    @Override
    public TaskView changePriority(Long id, TaskPriority priority) {
        TaskPriorityValidator.validate(priority);
        Task task = findOrThrow(id, null);
        ruleChain.checkPriorityChange(task);
        TaskPriority previous = priorityPolicy.effective(task.getPriority());
        if (previous == priority) {
            return taskMapper.toView(task);
        }
        task.setPriority(priority);
        Task saved = persist(task);
        events.publishEvent(new TaskPriorityChangedEvent(saved.getId(), previous, priority));
        return taskMapper.toView(saved);
    }

    @Override
    public TaskView changeStatus(Long id, TaskStatus target) {
        Task task = findOrThrow(id, null);
        ruleChain.checkStatusChange(task, target);
        TaskStatus previous = task.getStatus();
        task.setStatus(target);
        boolean completed = completionRecorder.record(task, target);
        Task saved = persist(task);
        events.publishEvent(new TaskStatusChangedEvent(saved.getId(), previous, target));
        if (completed) {
            events.publishEvent(new TaskCompletedEvent(saved.getId(), saved.getCompletedAt()));
        }
        return taskMapper.toView(saved);
    }

    @Override
    public TaskView reopen(Long id) {
        Task task = findOrThrow(id, null);
        ruleChain.checkReopen(task);
        TaskStatus previous = TaskReopenHelper.applyReopen(task, completionRecorder);
        Task saved = persist(task);
        TaskEventPublishingHelper.publishReopened(events, saved.getId(), previous, TaskReopenHelper.REOPEN_TARGET);
        return taskMapper.toView(saved);
    }

    @Override
    public TaskView assign(Long id, Long memberId) {
        Task task = findOrThrow(id, null);
        ruleChain.checkAssignment(task);
        Member member = memberService.requireMember(memberId);
        ruleChain.checkReassignment(task, member);
        Member previous = task.getAssignee();
        task.setAssignee(member);
        Task saved = persist(task);
        events.publishEvent(new TaskAssignedEvent(saved.getId(), member.getId(), previous == null ? null : previous.getId()));
        return taskMapper.toView(saved);
    }

    @Override
    public TaskView unassign(Long id) {
        Task task = findOrThrow(id, null);
        ruleChain.checkUnassignment(task);
        Member previous = task.getAssignee();
        if (previous == null) {
            return taskMapper.toView(task);
        }
        task.setAssignee(null);
        Task saved = persist(task);
        events.publishEvent(new TaskUnassignedEvent(saved.getId(), previous.getId()));
        return taskMapper.toView(saved);
    }
}

