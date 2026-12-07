package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Subscription;

/**
 * IF07: Window brightness read/write/restore and manual override observation port (NF4.3, NF4.5).
 */
public interface BrightnessPort {

    float getCurrentWindowBrightness();

    void setWindowBrightness(float brightnessOverride);

    void restoreWindowBrightness(float initialBrightness);

    Subscription observeManualBrightnessChange(Callback<Void> onUserManualChange);
}
