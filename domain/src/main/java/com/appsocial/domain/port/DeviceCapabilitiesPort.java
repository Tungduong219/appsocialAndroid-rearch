package com.appsocial.domain.port;

import com.appsocial.domain.model.DeviceCapabilities;

/**
 * IF07: Runtime hardware capability inspection port (AD07, NF1.3-NF1.4).
 */
public interface DeviceCapabilitiesPort {
    DeviceCapabilities getCapabilities();
}
