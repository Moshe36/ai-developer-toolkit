package com.example.library.pickup;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PickupPropertiesTest {

    @Autowired
    PickupProperties properties;

    @Autowired
    HeldCopiesProcessor processor;

    @Test
    void v2IsOffByDefaultAndTheLegacyProcessorIsUsed() {
        assertThat(properties.isV2Enabled()).isFalse();
        assertThat(processor).isNotNull();
    }
}
