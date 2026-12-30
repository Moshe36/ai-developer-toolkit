package com.example.tasktracker.web.dto;

import java.util.List;

public record OverdueByMemberView(List<MemberOverdueView> members, long unassignedOverdue) {
}
