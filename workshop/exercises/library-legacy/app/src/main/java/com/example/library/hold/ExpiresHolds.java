package com.example.library.hold;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a facade operation whose result depends on which holds are still running: {@link HoldExpiryAspect} ends the
 * expired holds first, before the operation's own transaction starts.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface ExpiresHolds {
}
