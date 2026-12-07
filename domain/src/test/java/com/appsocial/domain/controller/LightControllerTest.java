package com.appsocial.domain.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.DeviceCapabilities;
import com.appsocial.domain.model.LightAdjustment;
import com.appsocial.domain.model.SensorSample;
import com.appsocial.domain.port.BrightnessPort;
import com.appsocial.domain.port.CameraPort;
import com.appsocial.domain.port.SensorPort;
import org.junit.Test;

public class LightControllerTest {

    private static final class FakeSensorPort implements SensorPort {
        Callback<SensorSample> lightObserver;

        @Override
        public Subscription observePrivacySensors(Callback<SensorSample> observer) {
            return Subscription.NO_OP;
        }

        @Override
        public Subscription observeLightSensor(Callback<SensorSample> observer) {
            this.lightObserver = observer;
            return () -> this.lightObserver = null;
        }

        void emitLux(float lux) {
            if (lightObserver != null) {
                lightObserver.onComplete(SensorSample.light(lux, 100L));
            }
        }
    }

    private static final class FakeCameraPort implements CameraPort {
        boolean hasFlash = true;
        boolean torchEnabled = false;

        @Override
        public boolean hasFlashUnit() {
            return hasFlash;
        }

        @Override
        public void setTorchEnabled(boolean enabled) {
            this.torchEnabled = enabled;
        }

        @Override
        public void capturePhoto(Callback<Result<String, com.appsocial.domain.common.DomainError>> callback) {}

        @Override
        public void switchLens(Callback<Result<Boolean, com.appsocial.domain.common.DomainError>> callback) {}
    }

    private static final class FakeBrightnessPort implements BrightnessPort {
        float currentBrightness = 0.35f;
        float lastRestored = -99f;
        Callback<Void> manualObserver;

        @Override
        public float getCurrentWindowBrightness() {
            return currentBrightness;
        }

        @Override
        public void setWindowBrightness(float brightnessOverride) {
            this.currentBrightness = brightnessOverride;
        }

        @Override
        public void restoreWindowBrightness(float initialBrightness) {
            this.currentBrightness = initialBrightness;
            this.lastRestored = initialBrightness;
        }

        @Override
        public Subscription observeManualBrightnessChange(Callback<Void> onUserManualChange) {
            this.manualObserver = onUserManualChange;
            return () -> this.manualObserver = null;
        }

        void simulateUserChange() {
            if (manualObserver != null) {
                manualObserver.onComplete(null);
            }
        }
    }

    @Test
    public void boundaryLuxThresholdsAndCloseRestoreBehavior_K7() {
        FakeSensorPort sensorPort = new FakeSensorPort();
        FakeCameraPort cameraPort = new FakeCameraPort();
        FakeBrightnessPort brightnessPort = new FakeBrightnessPort();
        DeviceCapabilities caps = new DeviceCapabilities(true, true, true, true, true, true);

        LightController controller = new LightController(sensorPort, cameraPort, brightnessPort, caps);
        controller.startSession();
        controller.setCameraReady(true);

        // 49 lux -> >=80% brightness AND torch ON
        sensorPort.emitLux(49f);
        assertEquals(0.85f, brightnessPort.currentBrightness, 0.001f);
        assertTrue(cameraPort.torchEnabled);

        // 50 lux -> >=80% brightness AND torch OFF
        sensorPort.emitLux(50f);
        assertEquals(0.85f, brightnessPort.currentBrightness, 0.001f);
        assertFalse(cameraPort.torchEnabled);

        // 99 lux -> >=80% brightness AND torch OFF
        sensorPort.emitLux(99f);
        assertEquals(0.85f, brightnessPort.currentBrightness, 0.001f);
        assertFalse(cameraPort.torchEnabled);

        // 100 lux, 299 lux, 300 lux -> system default brightness AND torch OFF (C5)
        for (float lux : new float[]{100f, 299f, 300f}) {
            sensorPort.emitLux(lux);
            assertEquals(LightAdjustment.SYSTEM_DEFAULT_BRIGHTNESS, brightnessPort.currentBrightness, 0.001f);
            assertFalse(cameraPort.torchEnabled);
        }

        // Manual override pauses brightness intervention
        brightnessPort.simulateUserChange();
        sensorPort.emitLux(40f);
        assertEquals(LightAdjustment.SYSTEM_DEFAULT_BRIGHTNESS, brightnessPort.currentBrightness, 0.001f);
        assertTrue(cameraPort.torchEnabled);

        // Close restores initial pre-camera brightness (0.35f) and turns torch OFF
        controller.close();
        assertFalse(cameraPort.torchEnabled);
        assertEquals(0.35f, brightnessPort.lastRestored, 0.001f);
    }

    @Test
    public void noFlashUnit_keepsTorchDisabledEvenBelow50Lux() {
        FakeSensorPort sensorPort = new FakeSensorPort();
        FakeCameraPort cameraPort = new FakeCameraPort();
        cameraPort.hasFlash = false;
        FakeBrightnessPort brightnessPort = new FakeBrightnessPort();
        DeviceCapabilities caps = new DeviceCapabilities(true, false, true, true, true, true);

        LightController controller = new LightController(sensorPort, cameraPort, brightnessPort, caps);
        controller.startSession();
        controller.setCameraReady(true);

        sensorPort.emitLux(20f);
        assertEquals(0.85f, brightnessPort.currentBrightness, 0.001f);
        assertFalse(cameraPort.torchEnabled);
    }
}
