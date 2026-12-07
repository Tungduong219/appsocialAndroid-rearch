package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;

/**
 * IF07: Camera and torch control port shielding CameraX from domain and UI logic (AD07, AD08).
 */
public interface CameraPort {

    boolean hasFlashUnit();

    void setTorchEnabled(boolean enabled);

    void capturePhoto(Callback<Result<String, DomainError>> callback);

    void switchLens(Callback<Result<Boolean, DomainError>> callback);
}
