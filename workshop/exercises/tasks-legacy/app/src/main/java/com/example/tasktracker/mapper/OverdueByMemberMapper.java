package com.example.tasktracker.mapper;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.MemberOverdue;
import com.example.tasktracker.web.dto.MemberOverdueView;
import com.example.tasktracker.web.dto.OverdueByMemberView;

@Component
public class OverdueByMemberMapper {

    public MemberOverdueView toRowView(MemberOverdue row) {
        if (row == null) {
            return null;
        }
        return new MemberOverdueView(row.getMemberId(), row.getName(), row.getOverdue());
    }

    public OverdueByMemberView toView(List<MemberOverdue> rows, long unassignedOverdue) {
        return new OverdueByMemberView(rows.stream().map(this::toRowView).toList(), unassignedOverdue);
    }
}
