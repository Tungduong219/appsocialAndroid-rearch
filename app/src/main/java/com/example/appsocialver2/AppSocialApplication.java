package com.example.appsocialver2;

import android.app.Application;
import androidx.lifecycle.ViewModelProvider;
import com.appsocial.data.sync.OutboxSyncWorker;
import com.appsocial.data.sync.SyncCoordinator;
import com.appsocial.domain.controller.PrivacyController;
import com.appsocial.domain.port.AuthGateway;
import com.appsocial.domain.port.MediaPort;
import com.appsocial.presentation.common.HardwareBridge;
import com.appsocial.presentation.common.PresentationHost;

public final class AppSocialApplication extends Application
        implements PresentationHost, OutboxSyncWorker.DependencyBridge {

    private CompositionRoot compositionRoot;

    @Override
    public void onCreate() {
        super.onCreate();
        compositionRoot = new CompositionRoot(this);
    }

    @Override
    public ViewModelProvider.Factory getViewModelFactory() {
        return compositionRoot.getViewModelFactory();
    }

    @Override
    public PrivacyController getPrivacyController() {
        return compositionRoot.getPrivacyController();
    }

    @Override
    public HardwareBridge getHardwareBridge() {
        return compositionRoot;
    }

    @Override
    public MediaPort getMediaPort() {
        return compositionRoot.getMediaPort();
    }

    @Override
    public SyncCoordinator getSyncCoordinator() {
        return compositionRoot.getSyncCoordinator();
    }

    @Override
    public AuthGateway getAuthGateway() {
        return compositionRoot.getAuthGateway();
    }
}
