package com.appsocial.domain.common;

/**
 * Time source abstraction allowing deterministic testing of debounces, leases, and timestamps.
 */
@FunctionalInterface
public interface Clock {
    Clock SYSTEM = System::currentTimeMillis;

    long nowMillis();
}
