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
@Order(110)
@ConditionalOnProperty(prefix = "tasktracker.audit", name = "member-read", havingValue = "true",
        matchIfMissing = true)
public class MemberReadAuditAspect {

    private static final Logger LOG = LoggerFactory.getLogger(MemberReadAuditAspect.class);

    @Around("@annotation(audited)")
    public Object audit(ProceedingJoinPoint joinPoint, AuditedMemberRead audited) throws Throwable {
        try {
            Object result = joinPoint.proceed();
            LOG.debug("Member read '{}' completed", audited.operation());
            return result;
        } catch (Throwable failure) {
            LOG.debug("Member read '{}' failed with {}", audited.operation(), failure.getClass().getSimpleName());
            throw failure;
        }
    }
}
