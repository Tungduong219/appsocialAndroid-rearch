package com.appsocial.device.display;

import android.app.Activity;
import android.content.ContentResolver;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Window;
import android.view.WindowManager;
import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.port.BrightnessPort;
import java.lang.ref.WeakReference;

/**
 * Controls Activity window brightness and listens for manual system-brightness overrides (NF4.3, NF4.5).
 */
public final class WindowBrightnessAdapter implements BrightnessPort {

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private WeakReference<Activity> activityRef = new WeakReference<>(null);

    public void attachActivity(Activity activity) {
        this.activityRef = new WeakReference<>(activity);
    }

    public void detachActivity(Activity activity) {
        if (activityRef.get() == activity) {
            this.activityRef = new WeakReference<>(null);
        }
    }

    @Override
    public float getCurrentWindowBrightness() {
        Activity activity = activityRef.get();
        if (activity == null) {
            return WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        }
        return activity.getWindow().getAttributes().screenBrightness;
    }

    @Override
    public void setWindowBrightness(float brightnessOverride) {
        applyBrightness(brightnessOverride);
    }

    @Override
    public void restoreWindowBrightness(float initialBrightness) {
        applyBrightness(initialBrightness);
    }

    @Override
    public Subscription observeManualBrightnessChange(Callback<Void> onUserManualChange) {
        Activity activity = activityRef.get();
        if (activity == null) {
            return Subscription.NO_OP;
        }
        ContentResolver resolver = activity.getApplicationContext().getContentResolver();
        ContentObserver observer = new ContentObserver(mainHandler) {
            @Override
            public void onChange(boolean selfChange) {
                onUserManualChange.onComplete(null);
            }
        };
        resolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
                false,
                observer
        );
        return () -> resolver.unregisterContentObserver(observer);
    }

    private void applyBrightness(float value) {
        mainHandler.post(() -> {
            Activity activity = activityRef.get();
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            Window window = activity.getWindow();
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.screenBrightness = value;
            window.setAttributes(lp);
        });
    }
}
