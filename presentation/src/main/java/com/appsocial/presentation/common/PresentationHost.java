package com.appsocial.presentation.common;

import androidx.lifecycle.ViewModelProvider;
import com.appsocial.domain.controller.PrivacyController;
import com.appsocial.domain.port.MediaPort;

/**
 * Implemented by Application in :app to supply CompositionRoot factories without :presentation knowing :data or :device.
 */
public interface PresentationHost {
    ViewModelProvider.Factory getViewModelFactory();
    PrivacyController getPrivacyController();
    HardwareBridge getHardwareBridge();
    MediaPort getMediaPort();
}
