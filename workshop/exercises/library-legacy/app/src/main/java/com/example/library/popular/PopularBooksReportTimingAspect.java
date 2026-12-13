package com.example.library.popular;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Logs the duration of annotated popular books reports; it never alters arguments or results. */
@Aspect
@Component
@Order(10)
public class PopularBooksReportTimingAspect {

    private static final Logger log = LoggerFactory.getLogger(PopularBooksReportTimingAspect.class);

    private final PopularBooksProperties properties;

    public PopularBooksReportTimingAspect(PopularBooksProperties properties) {
        this.properties = properties;
    }

    @Around("@annotation(timed)")
    public Object time(ProceedingJoinPoint joinPoint, PopularBooksReportTimed timed) throws Throwable {
        if (!properties.isTimingEnabled()) {
            return joinPoint.proceed();
        }
        long start = System.nanoTime();
        try {
            return joinPoint.proceed();
        } finally {
            log.debug("{} took {} us", timed.value(), (System.nanoTime() - start) / 1_000);
        }
    }
}
