package com.example.tasktracker.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.TaskPriority;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.mapper.TaskCountsQueryMapper;
import com.example.tasktracker.mapper.TaskCreateCommandMapper;
import com.example.tasktracker.mapper.TaskDescriptionCommandMapper;
import com.example.tasktracker.mapper.TaskDueDateCommandMapper;
import com.example.tasktracker.mapper.TaskFilterMapper;
import com.example.tasktracker.mapper.TaskTitleCommandMapper;
import com.example.tasktracker.processing.Processor;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.service.TaskCountsQuery;
import com.example.tasktracker.service.TaskCreateCommand;
import com.example.tasktracker.port.in.ChangeTaskDescriptionUseCase;
import com.example.tasktracker.service.TaskDescriptionValidator;
import com.example.tasktracker.service.TaskDueDateCommand;
import com.example.tasktracker.service.TaskDueDateValidator;
import com.example.tasktracker.service.TaskFilter;
import com.example.tasktracker.service.TaskFilterValidator;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.service.TaskTitleCommand;
import com.example.tasktracker.web.dto.AssignTaskRequest;
import com.example.tasktracker.web.dto.ChangeDescriptionRequest;
import com.example.tasktracker.web.dto.ChangeDueDateRequest;
import com.example.tasktracker.web.dto.ChangePriorityRequest;
import com.example.tasktracker.web.dto.ChangeStatusRequest;
import com.example.tasktracker.web.dto.ChangeTitleRequest;
import com.example.tasktracker.web.dto.CreateMemberRequest;
import com.example.tasktracker.web.dto.CreateTaskRequest;
import com.example.tasktracker.web.dto.MemberView;
import com.example.tasktracker.web.dto.TaskCountsView;
import com.example.tasktracker.web.dto.TaskView;

import jakarta.validation.Valid;

@RestController
public class TaskTrackerController {

    private final MemberService memberService;
    private final TaskService taskService;

    private final Processor<TaskFilter, List<TaskView>> taskSearchProcessor;
    private final TaskFilterMapper taskFilterMapper;
    private final Processor<TaskTitleCommand, TaskView> taskTitleProcessor;
    private final TaskTitleCommandMapper taskTitleCommandMapper;
    private final Processor<TaskCreateCommand, TaskView> taskCreateProcessor;
    private final TaskCreateCommandMapper taskCreateCommandMapper;
    private final TaskDescriptionValidator taskDescriptionValidator;
    private final TaskDueDateValidator taskDueDateValidator;
    private final Processor<TaskDueDateCommand, TaskView> taskDueDateProcessor;
    private final TaskDueDateCommandMapper taskDueDateCommandMapper;
    private final ChangeTaskDescriptionUseCase changeTaskDescriptionUseCase;
    private final TaskDescriptionCommandMapper taskDescriptionCommandMapper;
    private final Processor<TaskCountsQuery, TaskCountsView> taskCountsProcessor;
    private final TaskCountsQueryMapper taskCountsQueryMapper;
    private final TaskPriorityFacade taskPriorityFacade;

    public TaskTrackerController(MemberService memberService, TaskService taskService,
            Processor<TaskFilter, List<TaskView>> taskSearchProcessor, TaskFilterMapper taskFilterMapper,
            Processor<TaskTitleCommand, TaskView> taskTitleProcessor,
            TaskTitleCommandMapper taskTitleCommandMapper,
            Processor<TaskCreateCommand, TaskView> taskCreateProcessor,
            TaskCreateCommandMapper taskCreateCommandMapper, TaskDescriptionValidator taskDescriptionValidator,
            TaskDueDateValidator taskDueDateValidator,
            Processor<TaskDueDateCommand, TaskView> taskDueDateProcessor,
            TaskDueDateCommandMapper taskDueDateCommandMapper,
            ChangeTaskDescriptionUseCase changeTaskDescriptionUseCase,
            TaskDescriptionCommandMapper taskDescriptionCommandMapper,
            Processor<TaskCountsQuery, TaskCountsView> taskCountsProcessor,
            TaskCountsQueryMapper taskCountsQueryMapper, TaskPriorityFacade taskPriorityFacade) {
        this.memberService = memberService;
        this.taskService = taskService;
        this.taskSearchProcessor = taskSearchProcessor;
        this.taskFilterMapper = taskFilterMapper;
        this.taskTitleProcessor = taskTitleProcessor;
        this.taskTitleCommandMapper = taskTitleCommandMapper;
        this.taskCreateProcessor = taskCreateProcessor;
        this.taskCreateCommandMapper = taskCreateCommandMapper;
        this.taskDescriptionValidator = taskDescriptionValidator;
        this.taskDueDateValidator = taskDueDateValidator;
        this.taskDueDateProcessor = taskDueDateProcessor;
        this.taskDueDateCommandMapper = taskDueDateCommandMapper;
        this.changeTaskDescriptionUseCase = changeTaskDescriptionUseCase;
        this.taskDescriptionCommandMapper = taskDescriptionCommandMapper;
        this.taskCountsProcessor = taskCountsProcessor;
        this.taskCountsQueryMapper = taskCountsQueryMapper;
        this.taskPriorityFacade = taskPriorityFacade;
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    public MemberView createMember(@Valid @RequestBody CreateMemberRequest request) {
        return memberService.create(request);
    }

    @GetMapping("/members")
    public List<MemberView> listMembers() {
        return memberService.list();
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskView createTask(@Valid @RequestBody CreateTaskRequest request) {
        taskDescriptionValidator.validate(request.description());
        taskDueDateValidator.validate(request.dueDate());
        return taskCreateProcessor.process(taskCreateCommandMapper.toCommand(request));
    }

    @GetMapping("/tasks")
    public List<TaskView> listTasks(@RequestParam(name = "status", required = false) TaskStatus status,
            @RequestParam(name = "assigneeId", required = false) Long assigneeId,
            @RequestParam(name = "unassigned", required = false) Boolean unassigned,
            @RequestParam(name = Constants.Fields.OVERDUE, required = false) Boolean overdue,
            @RequestParam(name = Constants.Fields.PRIORITY, required = false) TaskPriority priority,
            @RequestParam(name = Constants.Fields.SORT, required = false) String sort,
            @RequestParam(name = Constants.Fields.DIRECTION, required = false) String direction,
            @RequestParam(name = Constants.Fields.SEARCH, required = false) String search) {
        TaskFilter filter = taskFilterMapper.toFilter(status, assigneeId, unassigned, overdue, priority, sort,
                direction, search);
        return taskSearchProcessor.process(TaskFilterValidator.validate(filter));
    }

    @GetMapping("/tasks/{id}")
    public TaskView getTask(@PathVariable Long id) {
        return taskService.get(id);
    }

    @PutMapping("/tasks/{id}/title")
    public TaskView changeTitle(@PathVariable Long id, @Valid @RequestBody ChangeTitleRequest request) {
        return taskTitleProcessor.process(taskTitleCommandMapper.toCommand(id, request));
    }

    @PutMapping("/tasks/{id}/description")
    public TaskView changeDescription(@PathVariable Long id, @RequestBody ChangeDescriptionRequest request) {
        taskDescriptionValidator.validate(request.description());
        return changeTaskDescriptionUseCase.changeDescription(taskDescriptionCommandMapper.toCommand(id, request));
    }

    @PutMapping("/tasks/{id}/due-date")
    public TaskView changeDueDate(@PathVariable Long id, @RequestBody ChangeDueDateRequest request) {
        taskDueDateValidator.validate(request.dueDate());
        return taskDueDateProcessor.process(taskDueDateCommandMapper.toCommand(id, request));
    }

    @DeleteMapping("/tasks/{id}/due-date")
    public TaskView removeDueDate(@PathVariable Long id) {
        return taskDueDateProcessor.process(taskDueDateCommandMapper.toRemovalCommand(id));
    }

    @PutMapping("/tasks/{id}/priority")
    public TaskView changePriority(@PathVariable Long id, @Valid @RequestBody ChangePriorityRequest request) {
        return taskPriorityFacade.changePriority(id, request);
    }

    @PutMapping("/tasks/{id}/status")
    public TaskView changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatusRequest request) {
        return taskService.changeStatus(id, request.status());
    }

    @PutMapping("/tasks/{id}/assignee")
    public TaskView assign(@PathVariable Long id, @Valid @RequestBody AssignTaskRequest request) {
        return taskService.assign(id, request.memberId());
    }

    @DeleteMapping("/tasks/{id}/assignee")
    public TaskView unassign(@PathVariable Long id) {
        return taskService.unassign(id);
    }

    @GetMapping("/reports/task-counts")
    public TaskCountsView taskCounts(@RequestParam(name = Constants.Fields.ASSIGNEE_ID, required = false) Long assigneeId) {
        return taskCountsProcessor.process(taskCountsQueryMapper.toQuery(assigneeId));
    }
}
