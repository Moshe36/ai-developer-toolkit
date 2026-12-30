package com.example.library.hold;

import java.time.Clock;
import java.time.Instant;

import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Just behind the invocation-exposing interceptor, which must stay first, so it runs outside the facade's transaction: the expiry commits on its own and holds no locks
 * when the operation starts.
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class HoldExpiryAspect {

    private final HoldExpiryService expiry;
    private final Clock clock;

    public HoldExpiryAspect(HoldExpiryService expiry, Clock clock) {
        this.expiry = expiry;
        this.clock = clock;
    }

    @Before("@annotation(com.example.library.hold.ExpiresHolds)")
    public void expireHolds() {
        expiry.expireDueHolds(Instant.now(clock));
    }
}
