package com.example.library.popular;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a popular books report operation whose duration is logged by {@link PopularBooksReportTimingAspect}. */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface PopularBooksReportTimed {

    String value() default PopularBooksConstants.DEFAULT_TIMER_NAME;
}
