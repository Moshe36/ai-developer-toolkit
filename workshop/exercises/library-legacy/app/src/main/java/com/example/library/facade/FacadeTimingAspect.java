package com.example.library.facade;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Logs every facade call with its duration; it never alters arguments or results. */
@Aspect
@Component
public class FacadeTimingAspect {

    private static final Logger log = LoggerFactory.getLogger(FacadeTimingAspect.class);

    @Around("execution(public * com.example.library.facade.LibraryFacade.*(..))")
    public Object time(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.nanoTime();
        try {
            return joinPoint.proceed();
        } finally {
            log.debug("{} took {} us", joinPoint.getSignature().getName(), (System.nanoTime() - start) / 1_000);
        }
    }
}
