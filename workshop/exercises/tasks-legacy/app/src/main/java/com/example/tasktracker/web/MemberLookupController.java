package com.example.tasktracker.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.web.dto.MemberView;

@RestController
public class MemberLookupController {

    private final MemberLookupFacade memberLookupFacade;

    public MemberLookupController(MemberLookupFacade memberLookupFacade) {
        this.memberLookupFacade = memberLookupFacade;
    }

    @GetMapping("/members/{id}")
    public MemberView getMember(@PathVariable Long id) {
        return memberLookupFacade.getMember(id);
    }
}
