package com.example.tasktracker.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

import com.example.tasktracker.exception.NotFoundException;

class ReportAuditAspectTest {

    static class Target {

        @AuditedReport(operation = "demo")
        public String ok() {
            return "report";
        }

        @AuditedReport(operation = "demo")
        public String missing() {
            throw new NotFoundException("Member", 1L, "assigneeId");
        }
    }

    private Target proxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new Target());
        factory.addAspect(new ReportAuditAspect());
        return factory.getProxy();
    }

    @Test
    void returnsTheResultUnchanged() {
        assertThat(proxy().ok()).isEqualTo("report");
    }

    @Test
    void rethrowsTheOriginalFailure() {
        assertThatThrownBy(() -> proxy().missing()).isInstanceOf(NotFoundException.class)
                .extracting("field").isEqualTo("assigneeId");
    }
}
