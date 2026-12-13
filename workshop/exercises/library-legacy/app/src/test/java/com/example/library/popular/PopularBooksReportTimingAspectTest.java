package com.example.library.popular;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;

class PopularBooksReportTimingAspectTest {

    private final PopularBooksProperties properties = new PopularBooksProperties();
    private final PopularBooksReportTimingAspect aspect = new PopularBooksReportTimingAspect(properties);
    private final ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);

    private PopularBooksReportTimed timed() throws NoSuchMethodException {
        return PopularBooksServiceImpl.class.getMethod("report", PopularBooksQuery.class)
                .getAnnotation(PopularBooksReportTimed.class);
    }

    @Test
    void returnsTheProceedResultWhenTimingIsOn() throws Throwable {
        when(joinPoint.proceed()).thenReturn("rows");

        assertThat(aspect.time(joinPoint, timed())).isEqualTo("rows");
        verify(joinPoint).proceed();
    }

    @Test
    void returnsTheProceedResultWhenTimingIsOff() throws Throwable {
        properties.setTimingEnabled(false);
        when(joinPoint.proceed()).thenReturn("rows");

        assertThat(aspect.time(joinPoint, timed())).isEqualTo("rows");
        verify(joinPoint).proceed();
        verify(joinPoint, never()).getSignature();
    }
}
