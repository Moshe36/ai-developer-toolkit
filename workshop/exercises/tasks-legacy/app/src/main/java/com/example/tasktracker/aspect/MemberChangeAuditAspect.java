package com.example.tasktracker.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(100)
public class MemberChangeAuditAspect {

    private static final Logger LOG = LoggerFactory.getLogger(MemberChangeAuditAspect.class);

    @Around("@annotation(audited)")
    public Object audit(ProceedingJoinPoint joinPoint, AuditedMemberChange audited) throws Throwable {
        try {
            Object result = joinPoint.proceed();
            LOG.debug("Member change '{}' completed", audited.operation());
            return result;
        } catch (Throwable failure) {
            LOG.debug("Member change '{}' failed with {}", audited.operation(),
                    failure.getClass().getSimpleName());
            throw failure;
        }
    }
}