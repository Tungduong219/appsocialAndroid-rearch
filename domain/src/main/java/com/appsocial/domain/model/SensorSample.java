package com.appsocial.domain.model;

/**
 * Pure-Java normalized hardware sensor sample decoupled from Android SensorEvent (AD10).
 */
public final class SensorSample {

    public enum Type {
        PROXIMITY,
        ACCELEROMETER,
        LIGHT
    }

    private final Type type;
    private final boolean proximityNear;
    private final float accelX;
    private final float accelY;
    private final float accelZ;
    private final float lux;
    private final long timestampMillis;

    private SensorSample(
            Type type,
            boolean proximityNear,
            float accelX,
            float accelY,
            float accelZ,
            float lux,
            long timestampMillis
    ) {
        this.type = type;
        this.proximityNear = proximityNear;
        this.accelX = accelX;
        this.accelY = accelY;
        this.accelZ = accelZ;
        this.lux = lux;
        this.timestampMillis = timestampMillis;
    }

    public static SensorSample proximity(boolean near, long timestampMillis) {
        return new SensorSample(Type.PROXIMITY, near, 0f, 0f, 0f, 0f, timestampMillis);
    }

    public static SensorSample accelerometer(float x, float y, float z, long timestampMillis) {
        return new SensorSample(Type.ACCELEROMETER, false, x, y, z, 0f, timestampMillis);
    }

    public static SensorSample light(float lux, long timestampMillis) {
        return new SensorSample(Type.LIGHT, false, 0f, 0f, 0f, lux, timestampMillis);
    }

    public Type getType() { return type; }
    public boolean isProximityNear() { return proximityNear; }
    public float getAccelX() { return accelX; }
    public float getAccelY() { return accelY; }
    public float getAccelZ() { return accelZ; }
    public float getLux() { return lux; }
    public long getTimestampMillis() { return timestampMillis; }
}
