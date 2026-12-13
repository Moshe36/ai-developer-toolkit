package com.example.tasktracker.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.MemberOverdue;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.mapper.OverdueByMemberMapper;
import com.example.tasktracker.rules.OverduePolicy;
import com.example.tasktracker.web.dto.OverdueByMemberView;

@Component
public class OverdueByMemberCalculator {

    private static final Comparator<MemberOverdue> ORDER = Comparator
            .comparingLong(MemberOverdue::getOverdue).reversed()
            .thenComparing(MemberOverdue::getName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(MemberOverdue::getMemberId);

    private final OverduePolicy overduePolicy;
    private final OverdueByMemberMapper mapper;

    public OverdueByMemberCalculator(OverduePolicy overduePolicy, OverdueByMemberMapper mapper) {
        this.overduePolicy = overduePolicy;
        this.mapper = mapper;
    }

    public OverdueByMemberView calculate(List<Member> members, List<Task> tasks) {
        Map<Long, Long> overdueByMember = new HashMap<>();
        long unassignedOverdue = 0;
        for (Task task : tasks) {
            if (!overduePolicy.isOverdue(task)) {
                continue;
            }
            if (task.getAssignee() == null) {
                unassignedOverdue++;
            } else {
                overdueByMember.merge(task.getAssignee().getId(), 1L, Long::sum);
            }
        }
        List<MemberOverdue> rows = calculateRows(members, overdueByMember);
        return mapper.toView(rows, unassignedOverdue);
    }

    public List<MemberOverdue> calculateRows(List<Member> members, Map<Long, Long> overdueByMember) {
        return members.stream()
                .map(member -> toRow(member, overdueByMember.getOrDefault(member.getId(), 0L)))
                .sorted(ORDER)
                .toList();
    }

    private MemberOverdue toRow(Member member, long overdue) {
        MemberOverdue row = new MemberOverdue();
        row.setMemberId(member.getId());
        row.setName(member.getName());
        row.setOverdue(overdue);
        return row;
    }
}
