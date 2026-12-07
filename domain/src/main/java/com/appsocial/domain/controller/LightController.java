package com.appsocial.domain.controller;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.DeviceCapabilities;
import com.appsocial.domain.model.LightAdjustment;
import com.appsocial.domain.model.SensorSample;
import com.appsocial.domain.port.BrightnessPort;
import com.appsocial.domain.port.CameraPort;
import com.appsocial.domain.port.SensorPort;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Pure-Java controller enforcing NF4.3, NF4.4, NF4.5 and assumption C5 during active camera sessions.
 */
public final class LightController {

    public static final float LOW_LIGHT_BRIGHTNESS_LUX = 100.0f;
    public static final float FLASH_THRESHOLD_LUX = 50.0f;
    public static final float BOOSTED_SCREEN_BRIGHTNESS = 0.85f;

    private final SensorPort sensorPort;
    private final CameraPort cameraPort;
    private final BrightnessPort brightnessPort;
    private final DeviceCapabilities capabilities;

    private final List<Callback<LightAdjustment>> listeners = new CopyOnWriteArrayList<>();

    private Subscription lightSubscription = Subscription.NO_OP;
    private Subscription manualBrightnessSubscription = Subscription.NO_OP;

    private boolean active = false;
    private boolean cameraReady = false;
    private boolean pausedByManualOverride = false;
    private float initialWindowBrightness = LightAdjustment.SYSTEM_DEFAULT_BRIGHTNESS;
    private LightAdjustment lastAdjustment = new LightAdjustment(
            LightAdjustment.SYSTEM_DEFAULT_BRIGHTNESS,
            false,
            false,
            null
    );

    public LightController(
            SensorPort sensorPort,
            CameraPort cameraPort,
            BrightnessPort brightnessPort,
            DeviceCapabilities capabilities
    ) {
        this.sensorPort = sensorPort;
        this.cameraPort = cameraPort;
        this.brightnessPort = brightnessPort;
        this.capabilities = capabilities;
    }

    public synchronized void startSession() {
        if (active) {
            return;
        }
        active = true;
        pausedByManualOverride = false;
        initialWindowBrightness = brightnessPort.getCurrentWindowBrightness();

        if (!capabilities.hasLightSensor()) {
            lastAdjustment = new LightAdjustment(
                    initialWindowBrightness,
                    false,
                    false,
                    "Thiết bị không có cảm biến ánh sáng; giữ cài đặt mặc định."
            );
            notifyListeners(lastAdjustment);
            return;
        }

        manualBrightnessSubscription = brightnessPort.observeManualBrightnessChange(ignored -> onUserManualBrightnessAdjustment());
        lightSubscription = sensorPort.observeLightSensor(this::onLightSample);
    }

    public synchronized void setCameraReady(boolean ready) {
        this.cameraReady = ready;
        if (!ready && active) {
            cameraPort.setTorchEnabled(false);
        }
    }

    public synchronized void onUserManualBrightnessAdjustment() {
        if (!active) {
            return;
        }
        pausedByManualOverride = true;
        brightnessPort.restoreWindowBrightness(LightAdjustment.SYSTEM_DEFAULT_BRIGHTNESS);
        lastAdjustment = new LightAdjustment(
                LightAdjustment.SYSTEM_DEFAULT_BRIGHTNESS,
                lastAdjustment.isTorchEnabled(),
                true,
                "Đã tạm dừng tự chỉnh sáng theo thao tác thủ công."
        );
        notifyListeners(lastAdjustment);
    }

    public synchronized void onLightSample(SensorSample sample) {
        if (!active || sample == null || sample.getType() != SensorSample.Type.LIGHT) {
            return;
        }
        float lux = sample.getLux();
        boolean shouldTorch = lux < FLASH_THRESHOLD_LUX && cameraReady && cameraPort.hasFlashUnit();
        cameraPort.setTorchEnabled(shouldTorch);

        float targetBrightness;
        if (pausedByManualOverride) {
            targetBrightness = LightAdjustment.SYSTEM_DEFAULT_BRIGHTNESS;
        } else if (lux < LOW_LIGHT_BRIGHTNESS_LUX) {
            targetBrightness = BOOSTED_SCREEN_BRIGHTNESS;
            brightnessPort.setWindowBrightness(targetBrightness);
        } else {
            // Assumption C5: 100..300 lux and >=300 lux both preserve system setting.
            targetBrightness = LightAdjustment.SYSTEM_DEFAULT_BRIGHTNESS;
            brightnessPort.setWindowBrightness(targetBrightness);
        }

        String notice = null;
        if (lux < FLASH_THRESHOLD_LUX && cameraReady && !cameraPort.hasFlashUnit()) {
            notice = "Thiếu sáng (<50 lux), camera hiện tại không hỗ trợ đèn flash.";
        } else if (lux < LOW_LIGHT_BRIGHTNESS_LUX) {
            notice = shouldTorch
                    ? "Thiếu sáng (<50 lux): đã tăng sáng màn hình & bật đèn trợ sáng."
                    : "Ánh sáng yếu (<100 lux): đã tăng sáng màn hình.";
        }

        lastAdjustment = new LightAdjustment(targetBrightness, shouldTorch, pausedByManualOverride, notice);
        notifyListeners(lastAdjustment);
    }

    /**
     * Single cleanup routine restoring pre-camera brightness, turning off torch, and unregistering listeners (NF4.5).
     */
    public synchronized void close() {
        if (!active) {
            return;
        }
        active = false;
        cameraReady = false;
        lightSubscription.close();
        lightSubscription = Subscription.NO_OP;
        manualBrightnessSubscription.close();
        manualBrightnessSubscription = Subscription.NO_OP;

        cameraPort.setTorchEnabled(false);
        brightnessPort.restoreWindowBrightness(initialWindowBrightness);
        lastAdjustment = new LightAdjustment(initialWindowBrightness, false, false, null);
        notifyListeners(lastAdjustment);
    }

    public Subscription observe(Callback<LightAdjustment> observer) {
        listeners.add(observer);
        observer.onComplete(lastAdjustment);
        return () -> listeners.remove(observer);
    }

    private void notifyListeners(LightAdjustment adjustment) {
        for (Callback<LightAdjustment> listener : listeners) {
            listener.onComplete(adjustment);
        }
    }
}
