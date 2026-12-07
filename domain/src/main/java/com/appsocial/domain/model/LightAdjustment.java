package com.appsocial.domain.model;

/**
 * Output directive produced by LightController for the active camera session (NF4.3-NF4.5).
 */
public final class LightAdjustment {

    /** Sentinel matching Android's WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE (-1.0f). */
    public static final float SYSTEM_DEFAULT_BRIGHTNESS = -1.0f;

    private final float screenBrightness;
    private final boolean torchEnabled;
    private final boolean pausedByManualOverride;
    private final String noticeMessage;

    public LightAdjustment(
            float screenBrightness,
            boolean torchEnabled,
            boolean pausedByManualOverride,
            String noticeMessage
    ) {
        this.screenBrightness = screenBrightness;
        this.torchEnabled = torchEnabled;
        this.pausedByManualOverride = pausedByManualOverride;
        this.noticeMessage = noticeMessage;
    }

    public float getScreenBrightness() { return screenBrightness; }
    public boolean isTorchEnabled() { return torchEnabled; }
    public boolean isPausedByManualOverride() { return pausedByManualOverride; }
    public String getNoticeMessage() { return noticeMessage; }
}
