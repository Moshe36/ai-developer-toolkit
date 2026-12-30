package com.example.tasktracker.service;

import com.example.tasktracker.web.dto.OverdueByMemberView;

public interface OverdueReportService {

    OverdueByMemberView overdueByMember(OverdueByMemberQuery query);
}
