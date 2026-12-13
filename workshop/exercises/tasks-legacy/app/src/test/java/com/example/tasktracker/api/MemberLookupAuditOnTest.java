package com.example.tasktracker.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import com.example.tasktracker.aspect.MemberReadAuditAspect;

class MemberLookupAuditOnTest extends AbstractApiTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void auditAspectIsRegisteredByDefault() {
        assertThat(context.getBeansOfType(MemberReadAuditAspect.class)).hasSize(1);
    }
}
