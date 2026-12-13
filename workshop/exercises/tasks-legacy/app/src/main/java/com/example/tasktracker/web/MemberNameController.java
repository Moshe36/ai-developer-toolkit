package com.example.tasktracker.web;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.web.dto.ChangeNameRequest;
import com.example.tasktracker.web.dto.MemberView;

import jakarta.validation.Valid;

@RestController
public class MemberNameController {

    private final MemberNameFacade memberNameFacade;

    public MemberNameController(MemberNameFacade memberNameFacade) {
        this.memberNameFacade = memberNameFacade;
    }

    @PutMapping("/members/{id}/name")
    public MemberView changeName(@PathVariable Long id, @Valid @RequestBody ChangeNameRequest request) {
        return memberNameFacade.changeName(id, request);
    }
}