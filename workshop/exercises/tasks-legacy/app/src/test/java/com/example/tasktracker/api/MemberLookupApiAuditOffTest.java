package com.example.tasktracker.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;

import com.example.tasktracker.aspect.MemberReadAuditAspect;

@TestPropertySource(properties = "tasktracker.audit.member-read=false")
class MemberLookupApiAuditOffTest extends MemberLookupApiTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void auditAspectIsNotRegisteredWhenSwitchedOff() {
        assertThat(context.getBeansOfType(MemberReadAuditAspect.class)).isEmpty();
    }
}
