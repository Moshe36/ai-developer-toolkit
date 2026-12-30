package com.example.tasktracker.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.aspect.AuditedReport;
import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.web.dto.OverdueByMemberView;

@Service
@Transactional(readOnly = true)
public class OverdueReportServiceImpl extends AbstractBaseEntityServiceImpl<Member, Long>
        implements OverdueReportService {

    private final TaskRepository taskRepository;
    private final OverdueByMemberCalculator calculator;

    public OverdueReportServiceImpl(MemberRepository memberRepository, TaskRepository taskRepository,
            OverdueByMemberCalculator calculator) {
        super(memberRepository, Constants.EntityNames.MEMBER);
        this.taskRepository = taskRepository;
        this.calculator = calculator;
    }

    @Override
    @AuditedReport(operation = Constants.Operations.OVERDUE_BY_MEMBER_REPORT)
    public OverdueByMemberView overdueByMember(OverdueByMemberQuery query) {
        List<Member> members = findAllOrderedById();
        List<Task> tasksWithDueDate = taskRepository.findByDueDateIsNotNull();
        return calculator.calculate(members, tasksWithDueDate);
    }
}
