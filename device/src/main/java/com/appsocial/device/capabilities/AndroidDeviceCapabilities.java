package com.appsocial.device.capabilities;

import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import com.appsocial.domain.model.DeviceCapabilities;
import com.appsocial.domain.port.DeviceCapabilitiesPort;

/**
 * Inspects actual device hardware capabilities at runtime for graceful degradation (AD07, NF1.3-NF1.4).
 */
public final class AndroidDeviceCapabilities implements DeviceCapabilitiesPort {

    private final Context appContext;

    public AndroidDeviceCapabilities(Context context) {
        this.appContext = context.getApplicationContext();
    }

    @Override
    public DeviceCapabilities getCapabilities() {
        PackageManager pm = appContext.getPackageManager();
        SensorManager sm = (SensorManager) appContext.getSystemService(Context.SENSOR_SERVICE);

        boolean hasCamera = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY);
        boolean hasFlash = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH);
        boolean hasLocation = pm.hasSystemFeature(PackageManager.FEATURE_LOCATION);
        boolean hasProximity = sm != null && sm.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null;
        boolean hasAccel = sm != null && sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null;
        boolean hasLight = sm != null && sm.getDefaultSensor(Sensor.TYPE_LIGHT) != null;

        return new DeviceCapabilities(hasCamera, hasFlash, hasLocation, hasProximity, hasAccel, hasLight);
    }
}
