package com.example.tasktracker.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

class MemberChangeAuditAspectTest {

    static class Target {

        @AuditedMemberChange(operation = "demo")
        public String ok() {
            return "done";
        }

        @AuditedMemberChange(operation = "demo")
        public String fails() {
            throw new IllegalStateException("boom");
        }
    }

    private Target proxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new Target());
        factory.addAspect(new MemberChangeAuditAspect());
        return factory.getProxy();
    }

    @Test
    void returnsTheResultUnchanged() {
        assertThat(proxy().ok()).isEqualTo("done");
    }

    @Test
    void rethrowsTheOriginalFailure() {
        assertThatThrownBy(() -> proxy().fails())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");
    }
}