package com.example.tasktracker.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.aspect.AuditedReport;
import com.example.tasktracker.common.Constants;
import com.example.tasktracker.config.ReportProperties;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.web.dto.CompletedTasksView;

@Service
@Transactional(readOnly = true)
public class CompletedTasksReportServiceImpl extends AbstractBaseEntityServiceImpl<Task, Long>
        implements CompletedTasksReportService {

    private final TaskRepository taskRepository;
    private final MemberService memberService;
    private final CompletedTasksCalculator calculator;
    private final ReportProperties properties;
    private final CompletedTasksWindowFactory windowFactory;

    public CompletedTasksReportServiceImpl(TaskRepository taskRepository, MemberService memberService,
            CompletedTasksCalculator calculator, ReportProperties properties,
            CompletedTasksWindowFactory windowFactory) {
        super(taskRepository, Constants.EntityNames.TASK);
        this.taskRepository = taskRepository;
        this.memberService = memberService;
        this.calculator = calculator;
        this.properties = properties;
        this.windowFactory = windowFactory;
    }

    @Override
    @AuditedReport(operation = Constants.Operations.COMPLETED_TASKS_REPORT)
    public CompletedTasksView completedTasks(CompletedTasksQuery query) {
        CompletedTasksRangeValidator.validate(query, properties.maxRangeDays());
        CompletedTasksWindow window = windowFactory.create(query);
        List<Task> tasks;
        if (query.assigneeId() == null) {
            tasks = taskRepository.findCompletedBetween(TaskStatus.DONE, window.getFrom(), window.getTo());
        } else {
            memberService.requireMember(query.assigneeId(), Constants.Fields.ASSIGNEE_ID);
            tasks = taskRepository.findByStatusAndAssigneeIdAndCompletedAtGreaterThanEqualAndCompletedAtLessThan(
                    TaskStatus.DONE, query.assigneeId(), window.getFrom(), window.getTo());
        }
        return calculator.calculate(query, tasks);
    }
}
