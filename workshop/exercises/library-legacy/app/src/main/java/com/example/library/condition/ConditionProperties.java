package com.example.library.condition;

import com.example.library.constants.ConditionConstants;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Copy condition switches bound from {@code library.condition} in application.yml. */
@ConfigurationProperties(prefix = ConditionConstants.PROPERTY_PREFIX)
public class ConditionProperties {

    private boolean v2Enabled;

    private boolean mapperV2Enabled;

    private boolean processorV2Enabled;

    private boolean listenerV2Enabled;

    public boolean isListenerV2Enabled() {
        return listenerV2Enabled;
    }

    public void setListenerV2Enabled(boolean listenerV2Enabled) {
        this.listenerV2Enabled = listenerV2Enabled;
    }

    public boolean isProcessorV2Enabled() {
        return processorV2Enabled;
    }

    public void setProcessorV2Enabled(boolean processorV2Enabled) {
        this.processorV2Enabled = processorV2Enabled;
    }

    public boolean isMapperV2Enabled() {
        return mapperV2Enabled;
    }

    public void setMapperV2Enabled(boolean mapperV2Enabled) {
        this.mapperV2Enabled = mapperV2Enabled;
    }

    public boolean isV2Enabled() {
        return v2Enabled;
    }

    public void setV2Enabled(boolean v2Enabled) {
        this.v2Enabled = v2Enabled;
    }
}
