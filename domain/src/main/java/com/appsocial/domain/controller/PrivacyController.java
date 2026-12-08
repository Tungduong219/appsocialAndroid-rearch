package com.appsocial.domain.controller;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Clock;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.DeviceCapabilities;
import com.appsocial.domain.model.PrivacyState;
import com.appsocial.domain.model.SensorSample;
import com.appsocial.domain.port.SensorPort;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Pure-Java privacy controller fusing proximity and face-down accelerometer signals in memory (AD02, CV3).
 * Never persists or logs behavioral sensor data (NF2.6).
 */
public final class PrivacyController {

    public interface DelayScheduler {
        Subscription schedule(long delayMillis, Runnable task);
    }

    public static final float FACE_DOWN_Z_THRESHOLD = -7.5f;
    public static final float ACCEL_LOW_PASS_ALPHA = 0.25f;
    public static final long DEFAULT_UNPROTECT_DEBOUNCE_MILLIS = 120L;

    private final SensorPort sensorPort;
    private final DeviceCapabilities capabilities;
    private final Clock clock;
    private final DelayScheduler scheduler;
    private final long unprotectDebounceMillis;

    private final List<Callback<PrivacyState>> listeners = new CopyOnWriteArrayList<>();

    private Subscription sensorSubscription = Subscription.NO_OP;
    private Subscription pendingRevealTask = Subscription.NO_OP;

    private boolean active = false;
    private boolean initializedReading = false;
    private boolean proximityNear = false;
    private boolean faceDown = false;
    private boolean manualProtected = false;
    private float filteredAccelZ = 9.81f;
    private boolean hasAccelSample = false;
    private long safeSinceMillis = -1L;

    private volatile PrivacyState currentState = PrivacyState.VISIBLE;

    public PrivacyController(
            SensorPort sensorPort,
            DeviceCapabilities capabilities,
            Clock clock,
            DelayScheduler scheduler
    ) {
        this(sensorPort, capabilities, clock, scheduler, DEFAULT_UNPROTECT_DEBOUNCE_MILLIS);
    }

    public PrivacyController(
            SensorPort sensorPort,
            DeviceCapabilities capabilities,
            Clock clock,
            DelayScheduler scheduler,
            long unprotectDebounceMillis
    ) {
        this.sensorPort = sensorPort;
        this.capabilities = capabilities;
        this.clock = clock;
        this.scheduler = scheduler;
        this.unprotectDebounceMillis = unprotectDebounceMillis;
    }

    public synchronized void start() {
        if (active) {
            return;
        }
        active = true;
        proximityNear = false;
        faceDown = false;
        hasAccelSample = false;
        filteredAccelZ = 9.81f;
        safeSinceMillis = -1L;

        if (!capabilities.hasAnyPrivacySensor()) {
            initializedReading = true;
            setStateLocked(manualProtected ? PrivacyState.PROTECTED : PrivacyState.VISIBLE);
            return;
        }

        // Section 4.2.4: protect sensitive screens during initial startup until a safe sample arrives.
        initializedReading = false;
        setStateLocked(PrivacyState.PROTECTED);
        sensorSubscription = sensorPort.observePrivacySensors(this::onSensorSample);
    }

    public synchronized void stop() {
        if (!active) {
            return;
        }
        active = false;
        manualProtected = false;
        safeSinceMillis = -1L;
        sensorSubscription.close();
        sensorSubscription = Subscription.NO_OP;
        pendingRevealTask.close();
        pendingRevealTask = Subscription.NO_OP;
    }

    public synchronized boolean isManualProtected() {
        return manualProtected;
    }

    public synchronized void setManualProtected(boolean enabled) {
        this.manualProtected = enabled;
        evaluateStateLocked(clock.nowMillis());
    }

    public PrivacyState getCurrentState() {
        return currentState;
    }

    public boolean isAnyPrivacySensorSupported() {
        return capabilities.hasAnyPrivacySensor();
    }

    public String getCapabilityNotice() {
        if (!capabilities.hasProximitySensor() && !capabilities.hasAccelerometer()) {
            return "Thiết bị không có cảm biến tiệm cận và gia tốc; dùng nút Che màn hình thủ công.";
        }
        if (!capabilities.hasProximitySensor()) {
            return "Thiết bị thiếu cảm biến tiệm cận; chỉ hỗ trợ phát hiện úp mặt.";
        }
        if (!capabilities.hasAccelerometer()) {
            return "Thiết bị thiếu cảm biến gia tốc; chỉ hỗ trợ phát hiện che cảm biến tiệm cận.";
        }
        return null;
    }

    public Subscription observeState(Callback<PrivacyState> observer) {
        listeners.add(observer);
        observer.onComplete(currentState);
        return () -> listeners.remove(observer);
    }

    public synchronized void onSensorSample(SensorSample sample) {
        if (!active || sample == null) {
            return;
        }
        long now = sample.getTimestampMillis() > 0 ? sample.getTimestampMillis() : clock.nowMillis();
        if (sample.getType() == SensorSample.Type.PROXIMITY) {
            proximityNear = sample.isProximityNear();
            evaluateAfterSampleLocked(now);
        } else if (sample.getType() == SensorSample.Type.ACCELEROMETER) {
            if (!hasAccelSample) {
                filteredAccelZ = sample.getAccelZ();
                hasAccelSample = true;
            } else {
                filteredAccelZ = filteredAccelZ + ACCEL_LOW_PASS_ALPHA * (sample.getAccelZ() - filteredAccelZ);
            }
            faceDown = filteredAccelZ < FACE_DOWN_Z_THRESHOLD;
            evaluateAfterSampleLocked(now);
        }
    }

    private void evaluateAfterSampleLocked(long now) {
        boolean firstSample = !initializedReading;
        initializedReading = true;
        if (firstSample && !isDangerLocked()) {
            safeSinceMillis = now;
            setStateLocked(PrivacyState.VISIBLE);
            return;
        }
        evaluateStateLocked(now);
    }

    private void evaluateStateLocked(long now) {
        if (isDangerLocked()) {
            safeSinceMillis = -1L;
            pendingRevealTask.close();
            pendingRevealTask = Subscription.NO_OP;
            // Immediate protection (0 ms debounce) to meet <= 0.5s NFR.
            setStateLocked(PrivacyState.PROTECTED);
            return;
        }

        if (currentState == PrivacyState.VISIBLE) {
            return;
        }

        if (safeSinceMillis < 0) {
            safeSinceMillis = now;
        }
        long elapsed = now - safeSinceMillis;
        if (elapsed >= unprotectDebounceMillis) {
            pendingRevealTask.close();
            pendingRevealTask = Subscription.NO_OP;
            setStateLocked(PrivacyState.VISIBLE);
        } else if (scheduler != null) {
            pendingRevealTask.close();
            long remaining = Math.max(1L, unprotectDebounceMillis - elapsed);
            pendingRevealTask = scheduler.schedule(remaining, this::onRevealTimerFired);
        }
    }

    private synchronized void onRevealTimerFired() {
        if (!active || isDangerLocked()) {
            return;
        }
        if (safeSinceMillis >= 0 && (clock.nowMillis() - safeSinceMillis) >= unprotectDebounceMillis) {
            setStateLocked(PrivacyState.VISIBLE);
        }
    }

    private boolean isDangerLocked() {
        return proximityNear || faceDown || manualProtected;
    }

    private void setStateLocked(PrivacyState nextState) {
        if (currentState == nextState) {
            return;
        }
        currentState = nextState;
        for (Callback<PrivacyState> listener : listeners) {
            listener.onComplete(nextState);
        }
    }
}
