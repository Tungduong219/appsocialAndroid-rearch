package com.appsocial.device.sensor;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.SensorSample;
import com.appsocial.domain.port.SensorPort;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Deterministic sensor source for K6/K7/K8 testing without hardware dependency (NF+1, NF+2).
 */
public final class FakeSensorAdapter implements SensorPort {

    private final List<Callback<SensorSample>> privacyObservers = new CopyOnWriteArrayList<>();
    private final List<Callback<SensorSample>> lightObservers = new CopyOnWriteArrayList<>();

    @Override
    public Subscription observePrivacySensors(Callback<SensorSample> observer) {
        privacyObservers.add(observer);
        return () -> privacyObservers.remove(observer);
    }

    @Override
    public Subscription observeLightSensor(Callback<SensorSample> observer) {
        lightObservers.add(observer);
        return () -> lightObservers.remove(observer);
    }

    public void emitProximity(boolean near) {
        SensorSample sample = SensorSample.proximity(near, System.currentTimeMillis());
        for (Callback<SensorSample> observer : privacyObservers) {
            observer.onComplete(sample);
        }
    }

    public void emitAccelerometer(float x, float y, float z) {
        SensorSample sample = SensorSample.accelerometer(x, y, z, System.currentTimeMillis());
        for (Callback<SensorSample> observer : privacyObservers) {
            observer.onComplete(sample);
        }
    }

    public void emitLux(float lux) {
        SensorSample sample = SensorSample.light(lux, System.currentTimeMillis());
        for (Callback<SensorSample> observer : lightObservers) {
            observer.onComplete(sample);
        }
    }
}
