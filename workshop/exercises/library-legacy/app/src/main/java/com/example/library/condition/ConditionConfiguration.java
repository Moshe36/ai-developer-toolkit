package com.example.library.condition;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ConditionProperties.class)
public class ConditionConfiguration {
}
