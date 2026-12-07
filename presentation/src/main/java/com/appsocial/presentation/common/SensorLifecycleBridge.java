package com.appsocial.presentation.common;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.controller.PrivacyController;
import com.appsocial.domain.model.PrivacyState;

/**
 * Lifecycle-scoped bridge connecting PrivacyController (background sensor thread) to UI thread overlay (CV3).
 */
public final class SensorLifecycleBridge implements DefaultLifecycleObserver {

    private final PrivacyController privacyController;
    private final PrivacyOverlayView overlayView;
    private final View contentContainer;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Subscription subscription = Subscription.NO_OP;

    public SensorLifecycleBridge(
            @NonNull PrivacyController privacyController,
            @NonNull PrivacyOverlayView overlayView,
            @Nullable View contentContainer
    ) {
        this.privacyController = privacyController;
        this.overlayView = overlayView;
        this.contentContainer = contentContainer;
    }

    @Override
    public void onResume(@NonNull LifecycleOwner owner) {
        subscription = privacyController.observeState(state ->
                mainHandler.post(() -> overlayView.applyState(state, contentContainer))
        );
        privacyController.start();
    }

    @Override
    public void onPause(@NonNull LifecycleOwner owner) {
        subscription.close();
        subscription = Subscription.NO_OP;
        privacyController.stop();
        overlayView.applyState(PrivacyState.VISIBLE, contentContainer);
    }
}
