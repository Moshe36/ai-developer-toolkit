package com.example.tasktracker.web;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.web.dto.ChangeEmailRequest;
import com.example.tasktracker.web.dto.MemberView;

import jakarta.validation.Valid;

@RestController
public class MemberEmailController {

    private final MemberEmailFacade memberEmailFacade;

    public MemberEmailController(MemberEmailFacade memberEmailFacade) {
        this.memberEmailFacade = memberEmailFacade;
    }

    @PutMapping("/members/{id}/email")
    public MemberView changeEmail(@PathVariable Long id, @Valid @RequestBody ChangeEmailRequest request) {
        return memberEmailFacade.changeEmail(id, request);
    }
}
