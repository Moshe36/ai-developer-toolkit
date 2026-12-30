package com.example.library.lending;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(LendingRulesProperties.class)
public class LendingConfiguration {
}
