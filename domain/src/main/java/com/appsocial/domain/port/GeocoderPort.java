package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.DomainError;
import com.appsocial.domain.common.Result;

/**
 * IF07: Reverse geocoding port running asynchronously off the UI thread (C9, Section 4.2.2).
 */
public interface GeocoderPort {

    void reverseGeocode(
            double latitude,
            double longitude,
            Callback<Result<String, DomainError>> callback
    );

    void cancelPending();
}
