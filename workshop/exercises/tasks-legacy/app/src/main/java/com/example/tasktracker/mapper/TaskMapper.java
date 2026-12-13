package com.example.tasktracker.mapper;

import java.time.Clock;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.example.tasktracker.config.RuleProperties;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.priority.ConfiguredTaskPriorityPolicy;
import com.example.tasktracker.priority.TaskPriorityPolicy;
import com.example.tasktracker.rules.ClockOverduePolicy;
import com.example.tasktracker.rules.OverduePolicy;
import com.example.tasktracker.web.dto.TaskView;

@Component
public class TaskMapper {

    private final MemberMapper memberMapper;
    private final OverduePolicy overduePolicy;
    private final TaskPriorityPolicy priorityPolicy;

    public TaskMapper(MemberMapper memberMapper) {
        this(memberMapper, new ClockOverduePolicy(Clock.systemUTC()));
    }

    public TaskMapper(MemberMapper memberMapper, OverduePolicy overduePolicy) {
        this(memberMapper, overduePolicy, new ConfiguredTaskPriorityPolicy(new RuleProperties(null)));
    }

    @Autowired
    public TaskMapper(MemberMapper memberMapper, OverduePolicy overduePolicy, TaskPriorityPolicy priorityPolicy) {
        this.memberMapper = memberMapper;
        this.overduePolicy = overduePolicy;
        this.priorityPolicy = priorityPolicy;
    }

    public TaskView toView(Task task) {
        return new TaskView(task.getId(), task.getTitle(), task.getDescription(), task.getStatus(),
                memberMapper.toView(task.getAssignee()), task.getDueDate(), overduePolicy.isOverdue(task),
                task.getCreatedAt(), task.getCompletedAt(),
                priorityPolicy.effective(task.getPriority()));
    }
}
