package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;
import com.appsocial.domain.model.GeoLocation;

/**
 * IF07: Device GPS boundary respecting explicit permissions and returning typed errors (C9).
 */
public interface LocationPort {

    boolean hasLocationPermission();

    void getCurrentLocation(Callback<Result<GeoLocation, DomainError>> callback);

    void cancelPending();
}
