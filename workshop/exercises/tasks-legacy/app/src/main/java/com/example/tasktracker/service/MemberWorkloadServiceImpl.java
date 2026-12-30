package com.example.tasktracker.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.web.dto.MemberWorkloadView;

@Service
@Transactional(readOnly = true)
public class MemberWorkloadServiceImpl extends AbstractBaseEntityServiceImpl<Member, Long>
        implements MemberWorkloadService {

    private final TaskRepository taskRepository;
    private final MemberWorkloadCalculator calculator;

    public MemberWorkloadServiceImpl(MemberRepository memberRepository, TaskRepository taskRepository,
            MemberWorkloadCalculator calculator) {
        super(memberRepository, Constants.EntityNames.MEMBER);
        this.taskRepository = taskRepository;
        this.calculator = calculator;
    }

    @Override
    public List<MemberWorkloadView> memberWorkload(MemberWorkloadQuery query) {
        List<Member> members = findAllOrderedById();
        return calculator.calculate(members, taskRepository.countByAssigneeAndStatus());
    }
}