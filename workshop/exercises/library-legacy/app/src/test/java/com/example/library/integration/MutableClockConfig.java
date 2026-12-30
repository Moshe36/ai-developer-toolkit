package com.example.library.integration;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class MutableClockConfig {

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock(FixedClockConfig.NOW);
    }
}
