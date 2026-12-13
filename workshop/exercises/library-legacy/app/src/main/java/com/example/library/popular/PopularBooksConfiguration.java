package com.example.library.popular;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PopularBooksProperties.class)
public class PopularBooksConfiguration {
}
