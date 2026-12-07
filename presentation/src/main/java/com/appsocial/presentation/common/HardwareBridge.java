package com.appsocial.presentation.common;

import android.app.Activity;
import androidx.annotation.NonNull;
import androidx.camera.view.PreviewView;
import androidx.lifecycle.LifecycleOwner;
import com.appsocial.domain.common.Callback;

/**
 * Minimal UI-to-device surface binding bridge implemented in :app CompositionRoot so :presentation stays decoupled from :device.
 */
public interface HardwareBridge {
    void bindCameraPreview(
            @NonNull LifecycleOwner lifecycleOwner,
            @NonNull PreviewView previewView,
            @NonNull Callback<Boolean> onCameraReady
    );

    void unbindCamera();

    void attachBrightnessHost(@NonNull Activity activity);

    void detachBrightnessHost(@NonNull Activity activity);
}
