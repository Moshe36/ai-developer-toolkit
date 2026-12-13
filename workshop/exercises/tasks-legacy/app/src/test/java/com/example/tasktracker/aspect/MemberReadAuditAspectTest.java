package com.example.tasktracker.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

import com.example.tasktracker.exception.NotFoundException;

class MemberReadAuditAspectTest {

    static class Target {

        @AuditedMemberRead(operation = "demo")
        public String ok() {
            return "found";
        }

        @AuditedMemberRead(operation = "demo")
        public String missing() {
            throw new NotFoundException("Member", 1L, null);
        }
    }

    private Target proxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new Target());
        factory.addAspect(new MemberReadAuditAspect());
        return factory.getProxy();
    }

    @Test
    void returnsTheResultUnchanged() {
        assertThat(proxy().ok()).isEqualTo("found");
    }

    @Test
    void rethrowsTheOriginalFailure() {
        assertThatThrownBy(() -> proxy().missing()).isInstanceOf(NotFoundException.class);
    }
}
