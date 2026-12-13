package com.example.tasktracker.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class ServiceLoggingAspect {

    private static final Logger LOG = LoggerFactory.getLogger(ServiceLoggingAspect.class);

    @Around("execution(public * com.example.tasktracker.service.*Service.*(..))")
    public Object logCall(ProceedingJoinPoint joinPoint) throws Throwable {
        LOG.debug("Calling {}", joinPoint.getSignature().toShortString());
        return joinPoint.proceed();
    }
}
