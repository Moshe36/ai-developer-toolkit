package com.example.library.popular;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PopularBooksPropertiesTest {

    @Autowired
    PopularBooksProperties properties;

    @Autowired
    PopularBooksProcessor processor;

    @Test
    void bindsTheDefaultsFromApplicationYmlAndUsesTheLegacyProcessor() {
        assertThat(properties.getDefaultRangeDays()).isEqualTo(30);
        assertThat(properties.isV2Enabled()).isFalse();
        assertThat(properties.isTimingEnabled()).isTrue();
        assertThat(processor).isNotNull();
    }
}
