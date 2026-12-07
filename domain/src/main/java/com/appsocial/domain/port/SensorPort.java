package com.appsocial.domain.port;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.SensorSample;

/**
 * IF07: Hardware sensor subscription boundary isolating Android SensorManager and sampling rates (AD02).
 */
public interface SensorPort {

    Subscription observePrivacySensors(Callback<SensorSample> observer);

    Subscription observeLightSensor(Callback<SensorSample> observer);
}
