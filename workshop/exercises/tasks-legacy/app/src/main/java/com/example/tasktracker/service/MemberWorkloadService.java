package com.example.tasktracker.service;

import java.util.List;

import com.example.tasktracker.web.dto.MemberWorkloadView;

public interface MemberWorkloadService {

    List<MemberWorkloadView> memberWorkload(MemberWorkloadQuery query);
}