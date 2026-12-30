package com.example.tasktracker.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(120)
@ConditionalOnProperty(prefix = "tasktracker.audit", name = "report", havingValue = "true", matchIfMissing = true)
public class ReportAuditAspect {

    private static final Logger LOG = LoggerFactory.getLogger(ReportAuditAspect.class);

    @Around("@annotation(audited)")
    public Object audit(ProceedingJoinPoint joinPoint, AuditedReport audited) throws Throwable {
        try {
            Object result = joinPoint.proceed();
            LOG.debug("Report '{}' completed", audited.operation());
            return result;
        } catch (Throwable failure) {
            LOG.debug("Report '{}' failed with {}", audited.operation(), failure.getClass().getSimpleName());
            throw failure;
        }
    }
}
