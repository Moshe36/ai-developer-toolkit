package com.example.library.latefee;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(LateFeeProperties.class)
public class LateFeeConfiguration {
}
