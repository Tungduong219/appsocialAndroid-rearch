package com.appsocial.domain.model;

/**
 * Hardware capability descriptor used for graceful feature degradation (AD07, NF1.3-NF1.4).
 */
public final class DeviceCapabilities {

    private final boolean hasCamera;
    private final boolean hasFlash;
    private final boolean hasLocation;
    private final boolean hasProximitySensor;
    private final boolean hasAccelerometer;
    private final boolean hasLightSensor;

    public DeviceCapabilities(
            boolean hasCamera,
            boolean hasFlash,
            boolean hasLocation,
            boolean hasProximitySensor,
            boolean hasAccelerometer,
            boolean hasLightSensor
    ) {
        this.hasCamera = hasCamera;
        this.hasFlash = hasFlash;
        this.hasLocation = hasLocation;
        this.hasProximitySensor = hasProximitySensor;
        this.hasAccelerometer = hasAccelerometer;
        this.hasLightSensor = hasLightSensor;
    }

    public boolean hasCamera() { return hasCamera; }
    public boolean hasFlash() { return hasFlash; }
    public boolean hasLocation() { return hasLocation; }
    public boolean hasProximitySensor() { return hasProximitySensor; }
    public boolean hasAccelerometer() { return hasAccelerometer; }
    public boolean hasLightSensor() { return hasLightSensor; }

    public boolean hasAnyPrivacySensor() {
        return hasProximitySensor || hasAccelerometer;
    }
}
