package com.example.tasktracker.service;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.web.dto.TaskCountsView;

@Service
@Transactional(readOnly = true)
public class TaskReportServiceImpl extends AbstractBaseEntityServiceImpl<Task, Long> implements TaskReportService {

    private static final Sort BY_ID = Sort.by("id");

    private final TaskRepository taskRepository;
    private final MemberService memberService;
    private final TaskCountsCalculator calculator;

    public TaskReportServiceImpl(TaskRepository taskRepository, MemberService memberService,
            TaskCountsCalculator calculator) {
        super(taskRepository, Constants.EntityNames.TASK);
        this.taskRepository = taskRepository;
        this.memberService = memberService;
        this.calculator = calculator;
    }

    @Override
    public TaskCountsView taskCounts(TaskCountsQuery query) {
        List<Task> tasks;
        if (query.assigneeId() == null) {
            tasks = taskRepository.findAll(BY_ID);
        } else {
            memberService.requireMember(query.assigneeId(), Constants.Fields.ASSIGNEE_ID);
            tasks = taskRepository.findByAssigneeId(query.assigneeId(), BY_ID);
        }
        return calculator.calculate(tasks);
    }
}
