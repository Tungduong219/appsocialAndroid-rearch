package com.appsocial.device.sensor;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.SensorSample;
import com.appsocial.domain.port.SensorPort;

/**
 * Isolated sensor adapter delivering samples on a dedicated HandlerThread (SensorExecutor, AV2).
 * Sampling rate 50,000 us (20 Hz) meets NF3.1 (<=100 ms) while staying safely below 200 Hz API 31+ limit.
 */
public final class AndroidSensorAdapter implements SensorPort {

    public static final int SAMPLING_PERIOD_US = 50_000;
    public static final float PROXIMITY_NEAR_MAX_CM = 5.0f;

    private final SensorManager sensorManager;
    private final Sensor proximitySensor;
    private final Sensor accelerometerSensor;
    private final Sensor lightSensor;

    private HandlerThread sensorThread;
    private Handler sensorHandler;
    private int activeRegistrations = 0;

    public AndroidSensorAdapter(Context context) {
        this.sensorManager = (SensorManager) context.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            this.proximitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY);
            this.accelerometerSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            this.lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
        } else {
            this.proximitySensor = null;
            this.accelerometerSensor = null;
            this.lightSensor = null;
        }
    }

    @Override
    public synchronized Subscription observePrivacySensors(Callback<SensorSample> observer) {
        if (sensorManager == null || (proximitySensor == null && accelerometerSensor == null)) {
            return Subscription.NO_OP;
        }
        Handler handler = acquireHandlerLocked();
        final float proxThreshold = proximitySensor != null
                ? Math.min(proximitySensor.getMaximumRange(), PROXIMITY_NEAR_MAX_CM)
                : 0f;

        SensorEventListener listener = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                long nowMs = System.currentTimeMillis();
                if (event.sensor.getType() == Sensor.TYPE_PROXIMITY) {
                    boolean near = event.values[0] < proxThreshold;
                    observer.onComplete(SensorSample.proximity(near, nowMs));
                } else if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                    observer.onComplete(SensorSample.accelerometer(
                            event.values[0],
                            event.values[1],
                            event.values[2],
                            nowMs
                    ));
                }
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {}
        };

        if (proximitySensor != null) {
            sensorManager.registerListener(listener, proximitySensor, SAMPLING_PERIOD_US, handler);
        }
        if (accelerometerSensor != null) {
            sensorManager.registerListener(listener, accelerometerSensor, SAMPLING_PERIOD_US, handler);
        }

        return () -> releaseListener(listener);
    }

    @Override
    public synchronized Subscription observeLightSensor(Callback<SensorSample> observer) {
        if (sensorManager == null || lightSensor == null) {
            return Subscription.NO_OP;
        }
        Handler handler = acquireHandlerLocked();
        SensorEventListener listener = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                if (event.sensor.getType() == Sensor.TYPE_LIGHT) {
                    observer.onComplete(SensorSample.light(event.values[0], System.currentTimeMillis()));
                }
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {}
        };
        sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_UI, handler);
        return () -> releaseListener(listener);
    }

    private Handler acquireHandlerLocked() {
        if (sensorThread == null || !sensorThread.isAlive()) {
            sensorThread = new HandlerThread("SensorExecutorThread", Process.THREAD_PRIORITY_MORE_FAVORABLE);
            sensorThread.start();
            sensorHandler = new Handler(sensorThread.getLooper());
        }
        activeRegistrations++;
        return sensorHandler;
    }

    private synchronized void releaseListener(SensorEventListener listener) {
        if (sensorManager != null) {
            sensorManager.unregisterListener(listener);
        }
        activeRegistrations = Math.max(0, activeRegistrations - 1);
        if (activeRegistrations == 0 && sensorThread != null) {
            sensorThread.quitSafely();
            sensorThread = null;
            sensorHandler = null;
        }
    }
}
