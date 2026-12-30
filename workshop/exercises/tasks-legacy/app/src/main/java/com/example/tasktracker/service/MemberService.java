package com.example.tasktracker.service;

import java.util.List;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.web.dto.CreateMemberRequest;
import com.example.tasktracker.web.dto.MemberView;

public interface MemberService {

    MemberView create(CreateMemberRequest request);

    List<MemberView> list();

    MemberView get(Long id);

    MemberView changeEmail(Long id, String email);

    MemberView changeName(Long id, String name);

    MemberView changeWipLimit(Long id, int wipLimit);

    Member requireMember(Long id);

    Member requireMember(Long id, String field);
}


